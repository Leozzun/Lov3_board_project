package web.mvc.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 사진에서 칸 그대로 옮겨 적은 표 → 과목 목록 (순수 함수, U4-5, 2026-12-09)
 * 모델에게는 해석 없이 {"header":[...], "rows":[[...]]}만 받고, 요일·시각은 여기서 계산 (모델이 요일 열을 밀려 읽는 문제 때문)
 * - 칸 안 구분: 줄바꿈과 " / " 둘 다
 * - 요일 열: header 칸이 월·화·…·일(월요일, MON, Monday도)이면 그 위치가 그 요일. 나머지 중 "시간"·"교시"가 들어간 열(없으면 요일이 아닌 첫 열)이 시간 열
 * - 시각: 시간 열에서 "18:20~19:05"(~ - – —)를 읽음, 없고 교시 번호만 있으면 periods("화 3")
 * - 과목 칸 (2026-12-09 고려대 캡처 후 수정, 학교마다 칸 안 줄 순서가 다름: 신구대 이름·교수·강의실 / 고려대 과목코드·이름·강의실·교수)
 *   · 객체 {"code","name","professor","room"}이면 AI가 나눈 값을 그대로 씀
 *   · 문자열이면 줄로 나눠 추정: 과목코드 모양 줄(PHIL154 - 04, BUSS416-00)은 버리고 첫 줄 = 이름,
 *     나머지 줄은 순서와 상관없이 숫자 없는 사람 이름 = 교수, 숫자가 있거나 관·호·동·실로 끝나는 첫 줄 = 강의실
 *   · 이름이 과목코드 모양이면 이름으로 쓰지 않고 칸의 다른 값에서 이름을 찾음 (과목코드는 저장 안 함, 다른 값이 없으면 그대로 둠)
 * - 목록형(한 행 = 한 과목): header에 요일이 없고 "과목명"·"교과목명"·"강의시간" 같은 열이 있으면 열 이름으로 과목을 만듦
 *   강의시간 칸의 "화(1) 교양관 210호 / 목(1) 교양관 210호" → periods "화 1, 목 1" + 강의실, "화 09:00-10:15"처럼 시각이면 times, 학점 "3(3)" → 3
 * - 결과는 TimetableDraftParser의 courses 형식이라 그다음 합치기(같은 이름, 15분 이하 간격)를 그대로 거침
 * - 요일 확인 경고(checkDays): 행의 칸 수가 header와 다름, header에 요일이 없음, 요일이 순서대로가 아니거나 중간에 빠짐
 */
public final class TimetableGridParser {

    private TimetableGridParser() {
    }

    private static final List<String> DAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
    private static final List<String> KOREAN_DAYS = List.of("월", "화", "수", "목", "금", "토", "일");
    private static final Map<String, Integer> ENGLISH_DAYS = Map.ofEntries(
            Map.entry("MON", 1), Map.entry("MONDAY", 1), Map.entry("TUE", 2), Map.entry("TUES", 2), Map.entry("TUESDAY", 2),
            Map.entry("WED", 3), Map.entry("WEDNESDAY", 3), Map.entry("THU", 4), Map.entry("THUR", 4), Map.entry("THURS", 4), Map.entry("THURSDAY", 4),
            Map.entry("FRI", 5), Map.entry("FRIDAY", 5), Map.entry("SAT", 6), Map.entry("SATURDAY", 6), Map.entry("SUN", 7), Map.entry("SUNDAY", 7));
    private static final Pattern KOREAN_DAY = Pattern.compile("^([월화수목금토일])(요일)?$");
    private static final Pattern TIME_RANGE = Pattern.compile("(\\d{1,2}):(\\d{2})\\s*[~\\-–—]\\s*(\\d{1,2}):(\\d{2})");
    private static final Pattern PERIOD_NO = Pattern.compile("^(\\d{1,2})\\s*(교시)?$");
    private static final Pattern SPLIT = Pattern.compile("\\r?\\n|\\s+/\\s+");
    private static final Pattern PERSON = Pattern.compile("^([가-힣]{2,5}|[A-Za-z][A-Za-z .'-]{1,29})$");
    private static final Pattern ROOM = Pattern.compile(".*\\d.*|.*(관|호|동|실)$");
    private static final Pattern DIGIT = Pattern.compile(".*\\d.*");
    // 과목코드: 영문 2~5자 + 숫자 3~4자 (+ 영문 1자), 뒤에 분반 (예: PHIL154 - 04, BUSS416-00, COSE101)
    private static final Pattern CODE = Pattern.compile("^[A-Za-z]{2,5}\\s*\\d{3,4}[A-Za-z]?(\\s*[-–—_]\\s*[A-Za-z0-9]{1,3})?$");
    // 목록형 강의시간: 요일(교시) 강의실 / 요일 시각~시각 강의실
    private static final Pattern LIST_SLOT = Pattern.compile(
            "([월화수목금토일])\\s*(?:\\(\\s*([0-9][0-9,~\\-\\s]*)\\)|(\\d{1,2}:\\d{2})\\s*[~\\-–—]\\s*(\\d{1,2}:\\d{2}))\\s*([^/\\n,]*?)\\s*(?=$|[/\\n,]|[월화수목금토일]\\s*(?:\\(|\\d{1,2}:))");
    private static final Pattern LEADING_NUMBER = Pattern.compile("^\\s*(\\d+(?:\\.\\d+)?)");

    public record Grid(ArrayNode courses, boolean checkDays) {
    }

    // header·rows가 있으면 표로 계산. 표가 아니면(rows가 비었으면) null → 호출한 쪽이 courses를 그대로 씀
    public static Grid toCourses(JsonNode header, JsonNode rows) {
        if (rows == null || !rows.isArray() || rows.isEmpty()) return null;
        List<String> head = new ArrayList<>();
        if (header != null && header.isArray()) header.forEach(h -> head.add(h.asText("").strip()));

        Map<Integer, Integer> dayOfColumn = new LinkedHashMap<>();       // 열 위치 → 요일(1~7)
        for (int i = 0; i < head.size(); i++) {
            Integer day = dayOf(head.get(i));
            if (day != null) dayOfColumn.put(i, day);
        }
        if (dayOfColumn.isEmpty() && isListHeader(head)) return new Grid(listCourses(head, rows), false);
        boolean checkDays = dayOfColumn.isEmpty() || !inOrderWithoutGap(new ArrayList<>(dayOfColumn.values()));
        int timeColumn = timeColumn(head, dayOfColumn.keySet());

        ArrayNode courses = JsonNodeFactory.instance.arrayNode();
        for (JsonNode row : rows) {
            if (!row.isArray()) { checkDays = true; continue; }
            if (row.size() != head.size()) checkDays = true;             // 칸이 밀렸을 수 있음 → 버리지 않고 계산하되 경고
            List<String> timeLines = timeColumn >= 0 && timeColumn < row.size() ? lines(row.get(timeColumn).asText("")) : List.of();
            String[] range = timeRange(timeLines);
            Integer period = periodNo(timeLines);

            for (Map.Entry<Integer, Integer> col : dayOfColumn.entrySet()) {
                if (col.getKey() >= row.size()) continue;
                Cell cell = cell(row.get(col.getKey()));
                if (cell == null) continue;
                courses.add(course(cell, col.getValue(), range, period));
            }
        }
        return new Grid(courses, checkDays);
    }

    private record Cell(String name, String professor, String room) {
    }

    // 칸 하나 → 이름·교수·강의실. 빈 칸이면 null
    private static Cell cell(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) return null;
        if (node.isObject()) return objectCell(node);
        return textCell(lines(node.asText("")));
    }

    // AI가 나눠 준 칸: 값 그대로. 이름이 비었거나 과목코드 모양이면 다른 값(code·교수·강의실 순)에서 과목코드가 아닌 것을 이름으로
    private static Cell objectCell(JsonNode node) {
        String name = value(node.path("name"));
        String code = value(node.path("code"));
        String professor = value(node.path("professor"));
        String room = value(node.path("room"));
        if (name == null || isCode(name)) {
            String found = null;
            for (String other : new String[]{code, professor, room}) {
                if (other != null && !isCode(other)) { found = other; break; }
            }
            if (found != null) {
                if (found.equals(professor)) professor = null;
                else if (found.equals(room)) room = null;
                name = found;
            }
        }
        if (name == null) name = code;                                    // 다른 값이 없으면 과목코드라도 (미리보기에서 고침)
        if (name == null) return null;
        return new Cell(name, professor, room);
    }

    // 줄로 나눈 칸: 과목코드 줄은 버리고 첫 줄 = 이름, 나머지는 순서와 상관없이 교수·강의실
    private static Cell textCell(List<String> lines) {
        if (lines.isEmpty()) return null;
        List<String> rest = new ArrayList<>();
        String code = null;
        for (String l : lines) {
            if (isCode(l)) { if (code == null) code = l; } else rest.add(l);
        }
        if (rest.isEmpty()) return new Cell(code, null, null);            // 과목코드뿐이면 그대로 (미리보기에서 고침)
        String name = rest.remove(0);
        String professor = null, room = null;
        // 교수: 숫자 없는 사람 이름 모양 (강성관처럼 '관'으로 끝나는 이름도 교수로 먼저 봄), 강의실: 숫자가 있거나 관·호·동·실로 끝나는 첫 줄
        for (String l : rest) {
            boolean digit = DIGIT.matcher(l).matches();
            if (professor == null && !digit && PERSON.matcher(l).matches()) professor = l;
            else if (room == null && ROOM.matcher(l).matches()) room = l;
        }
        return new Cell(name, professor, room);
    }

    static boolean isCode(String value) {
        return value != null && CODE.matcher(value.strip()).matches();
    }

    private static ObjectNode course(Cell cell, int day, String[] range, Integer period) {
        ObjectNode c = JsonNodeFactory.instance.objectNode();
        c.put("name", cell.name());
        if (cell.professor() != null) c.put("professor", cell.professor()); else c.putNull("professor");
        if (cell.room() != null) c.put("room", cell.room()); else c.putNull("room");
        c.putNull("credit");
        ArrayNode times = c.putArray("times");
        if (range != null) {
            ObjectNode t = times.addObject();
            t.put("day", DAY_CODES.get(day - 1));
            t.put("start", range[0]);
            t.put("end", range[1]);
            c.putNull("periods");
        } else if (period != null) {
            c.put("periods", KOREAN_DAYS.get(day - 1) + " " + period);
        } else {
            c.putNull("periods");
        }
        return c;
    }

    // ---- 목록형 (한 행 = 한 과목) ----

    private static boolean isListHeader(List<String> head) {
        return nameColumn(head) >= 0;
    }

    // "교과목명"·"과목명"·"과목 이름"·"강좌명" (학수번호·과목코드 열은 제외)
    private static int nameColumn(List<String> head) {
        for (int i = 0; i < head.size(); i++) {
            String h = head.get(i).replaceAll("\\s+", "");
            if ((h.contains("과목명") || h.contains("과목이름") || h.contains("강좌명") || h.equals("과목")) && !h.contains("코드") && !h.contains("번호")) return i;
        }
        return -1;
    }

    private static int column(List<String> head, String... keywords) {
        for (int i = 0; i < head.size(); i++) {
            String h = head.get(i).replaceAll("\\s+", "");
            for (String k : keywords) if (h.contains(k)) return i;
        }
        return -1;
    }

    private static ArrayNode listCourses(List<String> head, JsonNode rows) {
        int nameCol = nameColumn(head);
        int professorCol = column(head, "교수", "교원", "강사");
        int creditCol = column(head, "학점");
        int timeCol = column(head, "강의시간", "수업시간", "시간");
        if (timeCol == creditCol) timeCol = column(head, "강의시간", "수업시간");   // "학점(시간)" 열과 헷갈리지 않게
        int roomCol = column(head, "강의실");
        if (roomCol == timeCol) roomCol = -1;                                     // "강의시간/강의실"처럼 한 열이면 시간 칸에서 읽음

        ArrayNode courses = JsonNodeFactory.instance.arrayNode();
        for (JsonNode row : rows) {
            if (!row.isArray()) continue;
            String name = at(row, nameCol);
            if (name == null || isCode(name)) continue;                        // 합계·빈 줄
            ObjectNode c = courses.addObject();
            c.put("name", name);
            putOrNull(c, "professor", at(row, professorCol));
            String creditText = at(row, creditCol);
            Matcher cm = creditText == null ? null : LEADING_NUMBER.matcher(creditText);
            if (cm != null && cm.find()) c.put("credit", cm.group(1)); else c.putNull("credit");

            ArrayNode times = c.putArray("times");
            String room = at(row, roomCol);
            Slots slots = slots(at(row, timeCol));
            for (String[] t : slots.times()) {
                ObjectNode tn = times.addObject();
                tn.put("day", t[0]);
                tn.put("start", t[1]);
                tn.put("end", t[2]);
            }
            List<String> periods = slots.periods();
            if (room == null) room = slots.room();
            putOrNull(c, "room", room);
            putOrNull(c, "periods", periods.isEmpty() ? null : String.join(", ", periods));
        }
        return courses;
    }

    /**
     * "화(1) 교양관 210호 / 목(1) 교양관 210호", "금(2-4) 법학관신관 201호", "월 09:00-10:15 공학관 101" 같은 글에서
     * 요일·교시(periods "화 1")·시각(times [MON, 09:00, 10:15])·첫 강의실을 뽑음. 묶음이 없으면 빈 결과 (TimetableDraftParser도 씀)
     */
    public record Slots(List<String> periods, List<String[]> times, String room) {
        public boolean isEmpty() {
            return periods.isEmpty() && times.isEmpty();
        }
    }

    public static Slots slots(String text) {
        List<String> periods = new ArrayList<>();
        List<String[]> times = new ArrayList<>();
        String room = null;
        if (text != null) {
            Matcher m = LIST_SLOT.matcher(text);
            while (m.find()) {
                String day = m.group(1);
                if (m.group(2) != null) {
                    periods.add(day + " " + m.group(2).replaceAll("\\s+", ""));
                } else {
                    times.add(new String[]{DAY_CODES.get(KOREAN_DAYS.indexOf(day)), hhmm(m.group(3)), hhmm(m.group(4))});
                }
                String slotRoom = m.group(5) == null ? "" : m.group(5).strip();
                if (room == null && !slotRoom.isEmpty()) room = slotRoom;
            }
        }
        return new Slots(periods, times, room);
    }

    private static String hhmm(String t) {
        String[] p = t.split(":");
        return pad(p[0]) + ":" + p[1];
    }

    private static String at(JsonNode row, int col) {
        if (col < 0 || col >= row.size()) return null;
        return value(row.get(col));
    }

    private static void putOrNull(ObjectNode c, String key, String v) {
        if (v != null) c.put(key, v); else c.putNull(key);
    }

    private static String value(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode() || node.isContainerNode()) return null;
        String v = node.asText("").strip();
        return v.isEmpty() || "null".equalsIgnoreCase(v) ? null : v;
    }

    // 요일 글자 → 1~7: 월·월요일·MON·Mon·Monday (없으면 null, TimetableDraftParser도 씀)
    static Integer dayOf(String header) {
        if (header == null) return null;
        String h = header.replaceAll("\\s+", "");
        Matcher m = KOREAN_DAY.matcher(h);
        if (m.matches()) return KOREAN_DAYS.indexOf(m.group(1)) + 1;
        return ENGLISH_DAYS.get(h.replace(".", "").toUpperCase(Locale.ROOT));
    }

    // 요일이 왼쪽부터 하루씩 늘어나는지 (월화수목금토 OK, 월화목 / 화월 은 경고)
    private static boolean inOrderWithoutGap(List<Integer> days) {
        for (int i = 1; i < days.size(); i++) {
            if (days.get(i) != days.get(i - 1) + 1) return false;
        }
        return true;
    }

    // "시간"·"교시"가 들어간 열, 없으면 요일이 아닌 첫 열 (없으면 -1)
    private static int timeColumn(List<String> head, Set<Integer> dayColumns) {
        for (int i = 0; i < head.size(); i++) {
            if (!dayColumns.contains(i) && (head.get(i).contains("시간") || head.get(i).contains("교시"))) return i;
        }
        for (int i = 0; i < head.size(); i++) {
            if (!dayColumns.contains(i)) return i;
        }
        return -1;
    }

    private static List<String> lines(String cell) {
        List<String> out = new ArrayList<>();
        for (String line : SPLIT.split(cell == null ? "" : cell)) {
            String l = line.strip();
            if (!l.isEmpty()) out.add(l);
        }
        return out;
    }

    private static String[] timeRange(List<String> timeLines) {
        for (String line : timeLines) {
            Matcher m = TIME_RANGE.matcher(line);
            if (m.find()) {
                return new String[]{pad(m.group(1)) + ":" + m.group(2), pad(m.group(3)) + ":" + m.group(4)};
            }
        }
        return null;
    }

    private static Integer periodNo(List<String> timeLines) {
        for (String line : timeLines) {
            Matcher m = PERIOD_NO.matcher(line);
            if (m.matches()) return Integer.parseInt(m.group(1));
        }
        return null;
    }

    private static String pad(String hour) {
        return hour.length() == 1 ? "0" + hour : hour;
    }
}
