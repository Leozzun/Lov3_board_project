package web.mvc.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import web.mvc.dto.timetable.CourseDraftDto;
import web.mvc.dto.timetable.CourseTimeDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI 출력 → 과목 초안 (순수 함수, U4-4). AI가 이상한 값을 줘도 여기서 한 번 거르고, 저장 때 기존 과목 검사로 또 거름
 * - 코드블록(```)은 벗기고, JSON이 아니면 FormatException (재시도 없음)
 * - 이름 없는 과목은 버림, 길이 넘으면 자르고 알림, 학점이 0~10·0.5 단위가 아니면 비우고 알림
 * - 요일 MON~SUN → 1~7, "HH:MM" 아니거나 시작 ≥ 끝이면 그 시간은 빼고 알림, 5분 단위가 아니면 가까운 5분으로 맞추고 알림
 * - 이름이 같은 과목(공백 유무·대소문자 차이 무시)은 한 과목으로 묶음: 교수·강의실은 처음 값, 학점은 있는 값, 시간대는 모아서
 *   같은 요일에 이어지거나 mergeGapMinutes(기본 15분) 이하로 붙은 시간대는 하나로, periods도 "화 2-5"처럼 합침 (2026-12-09)
 * - 과목은 최대 30개 (합친 뒤 기준, 넘으면 버리고 notices에 안내)
 * - 강의실이 여러 줄이면 공백으로 이어 붙이고, 30자를 넘으면 첫 줄만 (2026-12-10, 글·사진·격자·목록형 공통)
 * - 목록형 시간표를 받으려고 넓힘 (2026-12-09): times.day는 화·화요일·TUE·Tue 모두, periods는 문자열·배열·"화(1)",
 *   times 안의 {"day":"금","start":null,"end":null,"periods":"2-4"} → "금 2-4", 시간·교시가 다 비었으면 강의실·다른 값의 "화(1) 교양관 210호"에서 뽑음
 */
public final class TimetableDraftParser {

    private TimetableDraftParser() {
    }

    public static final int MAX_COURSES = 30;
    private static final int NAME_MAX = 50;
    private static final int TEXT_MAX = 30;
    private static final int PERIODS_MAX = 60;
    private static final List<String> DAYS = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
    private static final Pattern TIME = Pattern.compile("^(\\d{1,2}):(\\d{2})$");
    private static final List<String> KOREAN_DAYS = List.of("월", "화", "수", "목", "금", "토", "일");
    private static final Pattern PERIOD = Pattern.compile("([월화수목금토일])\\s*([0-9][0-9,~\\-\\s]*)");
    public static final int DEFAULT_MERGE_GAP_MINUTES = 15;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static class FormatException extends RuntimeException {
        public FormatException() {
            super("AI 응답 형식 오류");
        }
    }

    // checkDays: 사진 표에서 요일을 잘못 읽었을 수 있음 (TimetableGridParser 경고) → 화면이 주황 띠로 확인을 부탁
    public record Result(List<CourseDraftDto> courses, List<String> notices, boolean checkDays) {
    }

    public static Result parse(String modelText) {
        return parse(modelText, DEFAULT_MERGE_GAP_MINUTES);
    }

    /**
     * mergeGapMinutes: 같은 요일에서 이 간격(분) 이하로 붙은 시간대는 하나로 합침 (교시 사이 쉬는 시간, 기본 15분)
     * 교시마다 같은 과목이 반복된 표(예: 화 2~5교시가 칸마다 따로)도 모델 출력에 기대지 않고 여기서 한 과목·한 덩어리로 합침
     */
    public static Result parse(String modelText, int mergeGapMinutes) {
        JsonNode root;
        try {
            root = MAPPER.readTree(stripFence(modelText));
        } catch (Exception e) {
            throw new FormatException();
        }
        if (root == null || !root.isObject()) throw new FormatException();

        // 0) 사진: 칸 그대로 옮긴 표(header·rows)면 요일·시각을 여기서 계산, 표가 아니면 courses 그대로
        boolean checkDays = false;
        JsonNode courseNodes = root.path("courses");
        TimetableGridParser.Grid grid = TimetableGridParser.toCourses(root.path("header"), root.path("rows"));
        if (grid != null) {
            courseNodes = grid.courses();
            checkDays = grid.checkDays();
        } else if (!courseNodes.isArray()) {
            throw new FormatException();
        }

        // 1) 이름이 같은 과목(공백·대소문자 차이 무시)끼리 모음
        Map<String, Draft> byName = new LinkedHashMap<>();
        for (JsonNode c : courseNodes) {
            String name = text(c.path("name"));
            if (name == null) continue;                                  // 이름 없는 건 과목으로 안 봄
            Draft d = byName.computeIfAbsent(normalize(name), k -> new Draft(name));
            if (d.professor == null) d.professor = text(c.path("professor"));
            if (d.room == null) d.room = text(c.path("room"));
            if (d.creditNode == null && !isBlank(c.path("credit"))) d.creditNode = c.path("credit");
            List<String> periods = new ArrayList<>();
            List<CourseTimeDto> times = new ArrayList<>();
            readPeriods(c.path("periods"), periods, d);
            readPeriods(c.path("period"), periods, d);
            readTimes(c.path("times"), periods, times, d);
            // schedule: AI가 강의시간 칸을 글자 그대로 적은 것 (2026-12-10) → 요일·교시·시각·강의실을 여기서 계산
            String schedule = text(c.path("schedule"));
            if (schedule != null && !addSlots(schedule, periods, times, d)) d.badTime = true;
            // 시간·교시가 다 비었는데 강의실이나 다른 값에 "화(1) 교양관 210호" 묶음이 있으면 거기서 뽑음 (강의실은 강의실만 남김)
            if (periods.isEmpty() && times.isEmpty()) fromOtherFields(c, periods, times, d);
            d.periods.addAll(periods);
            d.times.addAll(times);
        }

        // 2) 과목마다 검사·정리 (30개까지)
        List<CourseDraftDto> courses = new ArrayList<>();
        List<String> notices = new ArrayList<>();
        int skipped = 0;
        for (Draft d : byName.values()) {
            if (courses.size() >= MAX_COURSES) { skipped++; continue; }
            List<String> problems = new ArrayList<>();
            String name = d.name;
            if (name.codePointCount(0, name.length()) > NAME_MAX) {
                name = cut(name, NAME_MAX);
                problems.add("과목 이름이 길어서 " + NAME_MAX + "자로 잘랐어요.");
            }
            String professor = shorten(d.professor, "교수", problems);
            String rawRoom = d.room;
            TimetableScheduleReader.Result inRoom = TimetableScheduleReader.read(rawRoom);
            if (!inRoom.isEmpty() && !inRoom.unreadable()) rawRoom = inRoom.room();   // 강의실에 "화(1) 교양관 210호"가 남았으면 강의실만
            rawRoom = joinRoomLines(rawRoom);                                  // 여러 줄이면 공백으로 (30자 넘으면 첫 줄만)
            String room = shorten(rawRoom, "강의실", problems);
            BigDecimal credit = credit(d.creditNode, problems);
            String periods = d.periods.isEmpty() ? null : cut(mergePeriods(d.periods), PERIODS_MAX);

            List<CourseTimeDto> times = mergeTimes(d.times, mergeGapMinutes);
            boolean badTime = d.badTime;
            if (times.size() > 7) { times = new ArrayList<>(times.subList(0, 7)); badTime = true; }
            if (badTime) problems.add("읽지 못한 시간이 있어요. 요일과 시간을 확인해 주세요.");
            if (d.rounded) problems.add("시간을 5분 단위로 맞췄어요.");
            if (d.dayCheck) problems.add("요일을 확인해 주세요.");
            if (d.periodUnreadable) problems.add("교시를 읽지 못했어요. 요일·교시를 확인해 주세요.");
            if (times.isEmpty() && periods != null) problems.add("교시만 있어서 시간을 못 넣었어요. '교시 → 시각'으로 채워 주세요.");
            else if (times.isEmpty() && !badTime) problems.add("시간이 없어요. 온라인 강의가 아니면 시간을 넣어 주세요.");

            courses.add(new CourseDraftDto(name, professor, room, credit, times, periods, problems));
        }
        if (skipped > 0) notices.add("과목은 " + MAX_COURSES + "개까지만 가져왔어요. (" + skipped + "개 제외)");
        return new Result(courses, notices, checkDays);
    }

    // 같은 이름 과목을 모으는 동안의 값
    private static class Draft {
        final String name;
        String professor;
        String room;
        JsonNode creditNode;
        final List<String> periods = new ArrayList<>();
        final List<CourseTimeDto> times = new ArrayList<>();
        boolean badTime;
        boolean rounded;
        boolean dayCheck;          // 요일 글자를 보정했거나(폭 → 목) 요일을 못 읽음
        boolean periodUnreadable;  // 붙여 쓴 교시가 연속으로 안 쪼개짐

        Draft(String name) {
            this.name = name;
        }
    }

    // periods: 문자열 "화 1, 목 1" / 배열 ["화 1","목 1"] / "화(1)"·"화(1) 교양관 210호" (괄호 묶음이면 요일·교시만, 강의실은 비어 있을 때 채움)
    private static void readPeriods(JsonNode node, List<String> out, Draft d) {
        if (node == null || node.isMissingNode() || node.isNull()) return;
        if (node.isArray()) { node.forEach(n -> readPeriods(n, out, d)); return; }
        String p = text(node);
        if (p == null) return;
        TimetableScheduleReader.Result slots = TimetableScheduleReader.read(p);
        if (!slots.periods().isEmpty()) {
            out.addAll(slots.periods());
            flags(slots, d);
            if (d.room == null) d.room = slots.room();
        } else {
            out.add(p);
        }
    }

    // times: [{day, start, end}] — day는 MON·Mon·Monday·월·월요일 모두. start·end 없이 periods("2-4")가 있으면 "금 2-4"로,
    // day에 "금(2-4)"처럼 묶음이 있거나 times가 글 하나면 묶음으로 읽음
    private static void readTimes(JsonNode node, List<String> periods, List<CourseTimeDto> out, Draft d) {
        if (node == null || node.isMissingNode() || node.isNull()) return;
        if (!node.isArray()) {
            if (text(node) != null && !addSlots(text(node), periods, out, d)) d.badTime = true;
            return;
        }
        for (JsonNode t : node) {
            if (!t.isObject()) {
                if (text(t) != null && !addSlots(text(t), periods, out, d)) d.badTime = true;
                continue;
            }
            String dayText = text(t.path("day"));
            Integer day = TimetableGridParser.dayOf(dayText);
            if (day == null && dayText != null && dayText.length() == 1 && TimetableScheduleReader.DAY_FIX.containsKey(dayText.charAt(0))) {
                day = KOREAN_DAYS.indexOf(String.valueOf(TimetableScheduleReader.DAY_FIX.get(dayText.charAt(0)))) + 1;   // "폭" → 목
                d.dayCheck = true;
            }
            String startText = text(t.path("start"));
            String endText = text(t.path("end"));
            String tp = text(t.path("periods")) != null ? text(t.path("periods")) : text(t.path("period"));
            if (startText == null && endText == null) {
                if (day != null && tp != null) {                              // {"day":"금","start":null,"end":null,"periods":"2-4"}
                    String nums = tp.replaceAll("[()교시\\s]", "");
                    if (nums.matches("[0-9][0-9,~\\-]*")) { periods.add(KOREAN_DAYS.get(day - 1) + " " + nums); continue; }
                    readPeriods(t.path(text(t.path("periods")) != null ? "periods" : "period"), periods, d);
                    continue;
                }
                if (dayText != null && addSlots(dayText, periods, out, d)) continue;   // day가 "금(2-4)"
                if (tp != null) { readPeriods(t.path(text(t.path("periods")) != null ? "periods" : "period"), periods, d); continue; }
                d.badTime = true;
                continue;
            }
            LocalTime start = time(startText);
            LocalTime end = time(endText);
            if (day == null || start == null || end == null) { d.badTime = true; continue; }
            LocalTime s5 = round5(start), e5 = round5(end);
            if (!s5.equals(start) || !e5.equals(end)) d.rounded = true;
            if (!s5.isBefore(e5)) { d.badTime = true; continue; }
            out.add(new CourseTimeDto(day, s5, e5));
        }
    }

    // 글 속 "요일(교시) 강의실"·"화123(강의실)"·"요일 시각~시각" 묶음 → periods·times (TimetableScheduleReader). 하나라도 뽑으면 true
    private static boolean addSlots(String value, List<String> periods, List<CourseTimeDto> out, Draft d) {
        TimetableScheduleReader.Result slots = TimetableScheduleReader.read(value);
        if (slots.isEmpty()) return false;
        flags(slots, d);
        periods.addAll(slots.periods());
        for (String[] t : slots.times()) {
            LocalTime start = time(t[1]), end = time(t[2]);
            if (start == null || end == null || !round5(start).isBefore(round5(end))) { d.badTime = true; continue; }
            if (!round5(start).equals(start) || !round5(end).equals(end)) d.rounded = true;
            out.add(new CourseTimeDto(DAYS.indexOf(t[0]) + 1, round5(start), round5(end)));
        }
        if (d.room == null) d.room = slots.room();
        return true;
    }

    private static void flags(TimetableScheduleReader.Result r, Draft d) {
        if (r.dayCorrected() || r.dayUnknown()) d.dayCheck = true;
        if (r.unreadable()) d.periodUnreadable = true;
    }

    // 강의실 → 그 밖의 글 값(name·professor 제외) → 교수 순으로 묶음을 찾음. 강의실에서 찾으면 강의실은 묶음 속 강의실만
    private static void fromOtherFields(JsonNode c, List<String> periods, List<CourseTimeDto> times, Draft d) {
        String room = text(c.path("room"));
        if (room != null && room.equals(d.room)) {
            TimetableScheduleReader.Result slots = TimetableScheduleReader.read(room);
            if (!slots.isEmpty()) {
                d.room = slots.room();
                addSlots(room, periods, times, d);
                return;
            }
        }
        List<String> keys = new ArrayList<>();
        c.fieldNames().forEachRemaining(keys::add);
        for (String key : keys) {
            if (Set.of("name", "professor", "room", "credit", "times", "periods", "period", "schedule", "code").contains(key)) continue;
            String v = text(c.path(key));
            if (v != null && addSlots(v, periods, times, d)) return;
        }
        String professor = text(c.path("professor"));
        if (professor != null && professor.equals(d.professor) && addSlots(professor, periods, times, d)) {
            d.professor = null;                                               // 교수 칸에 시간이 들어 있었음
        }
    }

    // 요일별로 시작 순 정렬 → 겹치거나 gap분 이하로 떨어진 시간대는 하나로 (예: 18:20~19:05 + 19:10~19:55 → 18:20~19:55)
    static List<CourseTimeDto> mergeTimes(List<CourseTimeDto> times, int gapMinutes) {
        List<CourseTimeDto> sorted = new ArrayList<>(times);
        sorted.sort(Comparator.comparingInt(CourseTimeDto::getDayOfWeek).thenComparing(CourseTimeDto::getStartTime));
        List<CourseTimeDto> merged = new ArrayList<>();
        for (CourseTimeDto t : sorted) {
            CourseTimeDto last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last != null && last.getDayOfWeek().equals(t.getDayOfWeek())
                    && !t.getStartTime().isAfter(last.getEndTime().plusMinutes(gapMinutes))) {
                if (t.getEndTime().isAfter(last.getEndTime())) last.setEndTime(t.getEndTime());
            } else {
                merged.add(new CourseTimeDto(t.getDayOfWeek(), t.getStartTime(), t.getEndTime()));
            }
        }
        return merged;
    }

    // "화 2", "화 3-4", "화 5" → "화 2-5" (요일 순, 이어진 교시는 범위로). 읽을 수 없으면 원문을 겹치지 않게 이어 붙임
    static String mergePeriods(List<String> periods) {
        Map<Integer, TreeSet<Integer>> byDay = new TreeMap<>();
        LinkedHashSet<String> raw = new LinkedHashSet<>();           // 읽을 수 없는 것("목135", 요일 없는 "7-9")은 원문 그대로 뒤에 붙임
        for (String p : periods) {
            Map<Integer, TreeSet<Integer>> one = new TreeMap<>();
            if (!readPeriodText(p, one)) { raw.add(p.strip()); continue; }
            one.forEach((day, nums) -> byDay.computeIfAbsent(day, k -> new TreeSet<>()).addAll(nums));
        }
        List<String> out = new ArrayList<>();
        byDay.forEach((day, nums) -> {
            List<String> runs = new ArrayList<>();
            Integer runStart = null, prev = null;
            for (int n : nums) {
                if (runStart == null) runStart = n;
                else if (n != prev + 1) { runs.add(run(runStart, prev)); runStart = n; }
                prev = n;
            }
            runs.add(run(runStart, prev));
            out.add(KOREAN_DAYS.get(day) + " " + String.join(",", runs));
        });
        out.addAll(raw);
        return String.join(", ", out);
    }

    // "화 1, 목 2-4" 같은 글을 모두 읽을 수 있으면 true (요일 + 1~20교시만, 그 밖의 글자가 남으면 false)
    private static boolean readPeriodText(String p, Map<Integer, TreeSet<Integer>> out) {
        Matcher m = PERIOD.matcher(p);
        boolean any = false;
        StringBuilder rest = new StringBuilder();
        int last = 0;
        while (m.find()) {
            rest.append(p, last, m.start());
            last = m.end();
            int day = KOREAN_DAYS.indexOf(m.group(1));
            for (String part : m.group(2).split(",")) {
                if (part.isBlank()) continue;
                String[] range = part.strip().split("\\s*[-~]\\s*");
                try {
                    int a = Integer.parseInt(range[0].strip());
                    int b = range.length > 1 && !range[1].isBlank() ? Integer.parseInt(range[1].strip()) : a;
                    if (a < 1 || b > 20 || b < a) return false;
                    for (int n = a; n <= b; n++) out.computeIfAbsent(day, k -> new TreeSet<>()).add(n);
                    any = true;
                } catch (NumberFormatException e) {
                    return false;
                }
            }
        }
        rest.append(p.substring(last));
        return any && rest.toString().replaceAll("[\\s,/]", "").isEmpty();
    }

    private static String run(int a, int b) {
        return a == b ? String.valueOf(a) : a + "-" + b;
    }

    // 같은 과목인지 볼 때: 공백은 모두 빼고 대소문자 무시 ("현장 S/W개발" = "현장S/W개발")
    private static String normalize(String name) {
        return name.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() || node.asText("").isBlank();
    }

    private static String stripFence(String text) {
        if (text == null) return "";
        String t = text.strip();
        if (t.startsWith("```")) {
            t = t.replaceFirst("^```[a-zA-Z]*\\s*", "");
            int end = t.lastIndexOf("```");
            if (end >= 0) t = t.substring(0, end);
        }
        return t.strip();
    }

    private static String text(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) return null;
        String v = node.asText("").strip();
        return v.isEmpty() || "null".equalsIgnoreCase(v) ? null : v;
    }

    // 강의실이 여러 줄("남관 409호\n기본소성실(BLS)실습실")이면 공백으로 이어 붙임. 이어 붙인 게 30자를 넘으면 첫 줄만 (2026-12-10)
    static String joinRoomLines(String room) {
        if (room == null) return null;
        List<String> lines = new ArrayList<>();
        for (String line : room.split("\\r?\\n")) {
            String l = line.strip();
            if (!l.isEmpty()) lines.add(l);
        }
        if (lines.isEmpty()) return null;
        String joined = String.join(" ", lines);
        return joined.codePointCount(0, joined.length()) > TEXT_MAX ? lines.get(0) : joined;
    }

    private static String shorten(String value, String label, List<String> problems) {
        if (value == null || value.codePointCount(0, value.length()) <= TEXT_MAX) return value;
        problems.add(label + "이(가) 길어서 " + TEXT_MAX + "자로 잘랐어요.");
        return cut(value, TEXT_MAX);
    }

    private static String cut(String value, int max) {
        return value.substring(0, value.offsetByCodePoints(0, Math.min(max, value.codePointCount(0, value.length()))));
    }

    private static BigDecimal credit(JsonNode node, List<String> problems) {
        if (isBlank(node)) return null;
        try {
            // "3(3)"처럼 학점(시간)으로 적힌 값은 앞의 학점만 (목록형 시간표, 2026-12-09)
            BigDecimal c = new BigDecimal(node.asText().strip().replaceFirst("^(\\d+(?:\\.\\d+)?)\\s*\\(.*\\)$", "$1"));
            if (c.signum() >= 0 && c.compareTo(BigDecimal.TEN) <= 0 && c.remainder(new BigDecimal("0.5")).signum() == 0) return c.setScale(1, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException ignored) {
        }
        problems.add("학점을 읽지 못했어요.");
        return null;
    }

    private static LocalTime time(String value) {
        if (value == null) return null;
        Matcher m = TIME.matcher(value);
        if (!m.matches()) return null;
        int h = Integer.parseInt(m.group(1)), min = Integer.parseInt(m.group(2));
        if (h > 23 || min > 59) return null;
        return LocalTime.of(h, min);
    }

    // 가까운 5분 (23:58 같은 끝 시각은 23:55로)
    private static LocalTime round5(LocalTime t) {
        int minutes = t.getHour() * 60 + t.getMinute();
        int r = Math.min((int) Math.round(minutes / 5.0) * 5, 23 * 60 + 55);
        return LocalTime.of(r / 60, r % 60);
    }
}
