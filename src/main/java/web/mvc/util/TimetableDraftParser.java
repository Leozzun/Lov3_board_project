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
 * - 과목은 최대 30개 (넘으면 버리고 notices에 안내)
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
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static class FormatException extends RuntimeException {
        public FormatException() {
            super("AI 응답 형식 오류");
        }
    }

    public record Result(List<CourseDraftDto> courses, List<String> notices) {
    }

    public static Result parse(String modelText) {
        JsonNode root;
        try {
            root = MAPPER.readTree(stripFence(modelText));
        } catch (Exception e) {
            throw new FormatException();
        }
        if (root == null || !root.path("courses").isArray()) throw new FormatException();

        List<CourseDraftDto> courses = new ArrayList<>();
        List<String> notices = new ArrayList<>();
        int skipped = 0;
        for (JsonNode c : root.path("courses")) {
            String name = text(c.path("name"));
            if (name == null) continue;                                  // 이름 없는 건 과목으로 안 봄
            if (courses.size() >= MAX_COURSES) { skipped++; continue; }
            List<String> problems = new ArrayList<>();
            if (name.codePointCount(0, name.length()) > NAME_MAX) {
                name = cut(name, NAME_MAX);
                problems.add("과목 이름이 길어서 " + NAME_MAX + "자로 잘랐어요.");
            }
            String professor = shorten(text(c.path("professor")), "교수", problems);
            String room = shorten(text(c.path("room")), "강의실", problems);
            BigDecimal credit = credit(c.path("credit"), problems);
            String periods = text(c.path("periods"));
            if (periods != null) periods = cut(periods, PERIODS_MAX);

            List<CourseTimeDto> times = new ArrayList<>();
            boolean badTime = false, rounded = false;
            for (JsonNode t : c.path("times")) {
                int day = DAYS.indexOf(Objects.toString(text(t.path("day")), "").toUpperCase(Locale.ROOT)) + 1;
                LocalTime start = time(text(t.path("start")));
                LocalTime end = time(text(t.path("end")));
                if (day == 0 || start == null || end == null) { badTime = true; continue; }
                LocalTime s5 = round5(start), e5 = round5(end);
                if (!s5.equals(start) || !e5.equals(end)) rounded = true;
                if (!s5.isBefore(e5)) { badTime = true; continue; }
                if (times.size() >= 7) { badTime = true; continue; }
                times.add(new CourseTimeDto(day, s5, e5));
            }
            if (badTime) problems.add("읽지 못한 시간이 있어요. 요일과 시간을 확인해 주세요.");
            if (rounded) problems.add("시간을 5분 단위로 맞췄어요.");
            if (times.isEmpty() && periods != null) problems.add("교시만 있어서 시간을 못 넣었어요. '교시 → 시각'으로 채워 주세요.");
            else if (times.isEmpty() && !badTime) problems.add("시간이 없어요. 온라인 강의가 아니면 시간을 넣어 주세요.");

            courses.add(new CourseDraftDto(name, professor, room, credit, times, periods, problems));
        }
        if (skipped > 0) notices.add("과목은 " + MAX_COURSES + "개까지만 가져왔어요. (" + skipped + "개 제외)");
        return new Result(courses, notices);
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

    private static String shorten(String value, String label, List<String> problems) {
        if (value == null || value.codePointCount(0, value.length()) <= TEXT_MAX) return value;
        problems.add(label + "이(가) 길어서 " + TEXT_MAX + "자로 잘랐어요.");
        return cut(value, TEXT_MAX);
    }

    private static String cut(String value, int max) {
        return value.substring(0, value.offsetByCodePoints(0, Math.min(max, value.codePointCount(0, value.length()))));
    }

    private static BigDecimal credit(JsonNode node, List<String> problems) {
        if (node == null || node.isNull() || node.isMissingNode() || node.asText("").isBlank()) return null;
        try {
            BigDecimal c = new BigDecimal(node.asText().strip());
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
