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
 * - 과목 칸: 첫 줄 = 이름, 다음 줄이 사람 이름처럼 보이면 교수, 그다음 숫자가 있거나 관·호·동·실로 끝나는 줄이 강의실(첫 줄만). 애매하면 이름만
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
                List<String> cell = lines(row.get(col.getKey()).asText(""));
                if (cell.isEmpty()) continue;
                courses.add(course(cell, col.getValue(), range, period));
            }
        }
        return new Grid(courses, checkDays);
    }

    private static ObjectNode course(List<String> cell, int day, String[] range, Integer period) {
        ObjectNode c = JsonNodeFactory.instance.objectNode();
        c.put("name", cell.get(0));
        List<String> rest = new ArrayList<>(cell.subList(1, cell.size()));
        String professor = null, room = null;
        // 교수: 숫자 없는 사람 이름 모양 (강성관처럼 '관'으로 끝나는 이름도 교수로 먼저 봄), 강의실: 그다음 줄이 숫자나 관·호·동·실로 끝나면
        if (!rest.isEmpty() && PERSON.matcher(rest.get(0)).matches() && !DIGIT.matcher(rest.get(0)).matches()) professor = rest.remove(0);
        if (!rest.isEmpty() && ROOM.matcher(rest.get(0)).matches()) room = rest.get(0);
        if (professor != null) c.put("professor", professor); else c.putNull("professor");
        if (room != null) c.put("room", room); else c.putNull("room");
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

    static Integer dayOf(String header) {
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
