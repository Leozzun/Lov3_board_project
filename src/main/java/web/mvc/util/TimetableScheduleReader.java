package web.mvc.util;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 강의시간 글 → 요일·교시·시각·강의실 (순수 함수, 2026-12-10). 사진 목록형·글 붙여넣기·격자형 목록 열이 모두 이걸로 읽음
 * AI는 강의시간을 해석하지 않고 schedule에 글자 그대로 적고, 계산은 여기서 함
 * 읽는 모양 (한 칸에 여러 묶음, "/"·줄바꿈·";"·"," 구분):
 * - 요일(교시) 강의실: "화(1) 교양관 210호", "금(2-4) 법학관신관 201호"
 * - 요일 + 붙여 쓴 교시(강의실): "화123(이공관5층503호)" → 화 1-3, "목101112" → 목 10-12, "수123456789101112" → 수 1-12
 *   붙여 쓴 숫자는 1씩 늘어나는 연속 교시로 쪼갬. 안 쪼개지면 원문을 periods에 남기고 unreadable
 * - 요일 교시: "화 1", "월 1-2, 수 3" / 요일 시각~시각: "월 09:00-10:15"
 * - 요일 글자 보정: AI가 비슷한 글자로 잘못 읽은 경우(폭→목 등, DAY_FIX) → 보정하고 dayCorrected
 * - 요일로 못 읽는 한 글자 + "(숫자)": 교시만 살리고 요일은 비움 → dayUnknown
 */
public final class TimetableScheduleReader {

    private TimetableScheduleReader() {
    }

    public static final String DAYS = "월화수목금토일";
    private static final List<String> DAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    /** AI가 요일을 비슷한 글자로 잘못 읽는 경우 (2026-12-10 고려대 캡처: 목 → 폭) */
    public static final Map<Character, Character> DAY_FIX = Map.ofEntries(
            Map.entry('폭', '목'), Map.entry('묵', '목'), Map.entry('묙', '목'),
            Map.entry('회', '화'), Map.entry('하', '화'),
            Map.entry('숙', '수'), Map.entry('슈', '수'),
            Map.entry('굼', '금'), Map.entry('큼', '금'), Map.entry('긍', '금'),
            Map.entry('윌', '월'), Map.entry('윋', '월'));

    // 묶음 시작: 앞이 글자·숫자가 아닌 곳의 한글 한 글자 + (교시) | 시각~시각 | 교시 숫자
    private static final Pattern SLOT = Pattern.compile(
            "(?<![가-힣A-Za-z0-9])([가-힣])\\s*(?:"
                    + "\\(\\s*(\\d{1,2}(?:\\s*[,~\\-]\\s*\\d{1,2})*)\\s*(?:교시)?\\s*\\)"
                    + "|(\\d{1,2}:\\d{2})\\s*[~\\-–—]\\s*(\\d{1,2}:\\d{2})"
                    + "|(\\d+(?:\\s*[,~\\-]\\s*\\d+)*)(?!\\s*(?:학점|시간|명|층|[:.]\\d))(?:\\s*교시)?)");
    private static final Pattern SEPARATOR = Pattern.compile("[/\\n;,]");
    private static final Pattern TRAILING_CREDIT = Pattern.compile("\\s+\\d+(?:\\.\\d)?\\s*학점\\s*$");

    public record Result(List<String> periods, List<String[]> times, String room,
                         boolean dayCorrected, boolean dayUnknown, boolean unreadable) {
        public boolean isEmpty() {
            return periods.isEmpty() && times.isEmpty();
        }
    }

    private record Found(int start, int end, Character day, boolean corrected, String periods, String[] time) {
    }

    public static Result read(String text) {
        List<String> periods = new ArrayList<>();
        List<String[]> times = new ArrayList<>();
        String room = null;
        boolean corrected = false, unknown = false, unreadable = false;
        if (text == null || text.isBlank()) return new Result(periods, times, null, false, false, false);

        List<Found> found = new ArrayList<>();
        Matcher m = SLOT.matcher(text);
        while (m.find()) {
            char c = m.group(1).charAt(0);
            Character day = DAYS.indexOf(c) >= 0 ? Character.valueOf(c) : DAY_FIX.get(c);
            boolean fixed = DAYS.indexOf(c) < 0 && day != null;
            if (day == null && m.group(2) == null) continue;              // 요일 아닌 글자는 "X(숫자)" 모양일 때만
            String nums = m.group(2) != null ? m.group(2) : m.group(5);
            String[] time = m.group(3) != null ? new String[]{hhmm(m.group(3)), hhmm(m.group(4))} : null;
            found.add(new Found(m.start(), m.end(), day, fixed, nums == null ? null : nums.replaceAll("\\s+", ""), time));
        }

        for (int i = 0; i < found.size(); i++) {
            Found f = found.get(i);
            if (f.corrected()) corrected = true;
            if (f.time() != null) {
                if (f.day() == null) { unknown = true; continue; }
                times.add(new String[]{DAY_CODES.get(DAYS.indexOf(f.day())), f.time()[0], f.time()[1]});
            } else {
                String p = periodsOf(f.periods(), !f.periods().matches(".*[,~\\-].*"));   // 기호가 없으면 붙여 쓴 교시
                if (p == null) {                                           // 연속 교시로 안 쪼개짐 → 원문 그대로
                    unreadable = true;
                    periods.add((f.day() == null ? "" : String.valueOf(f.day())) + f.periods());
                } else if (f.day() == null) {
                    unknown = true;
                    periods.add(p);
                } else {
                    periods.add(f.day() + " " + p);
                }
            }
            // 강의실: 묶음 뒤 ~ 다음 묶음 또는 구분자 앞
            int end = i + 1 < found.size() ? found.get(i + 1).start() : text.length();
            Matcher sep = SEPARATOR.matcher(text).region(f.end(), end);
            if (sep.find()) end = sep.start();
            String r = cleanRoom(text.substring(f.end(), end));
            if (room == null && r != null) room = r;
        }
        return new Result(periods, times, room, corrected, unknown, unreadable);
    }

    // 강의실에서 괄호·앞뒤 기호·끝의 "3학점"을 뺌
    private static String cleanRoom(String raw) {
        String r = raw.strip();
        if (r.startsWith("(") && r.endsWith(")")) r = r.substring(1, r.length() - 1).strip();
        r = TRAILING_CREDIT.matcher(r).replaceAll("");
        r = r.replaceAll("^[\\s\\-–—:·]+|[\\s\\-–—:·]+$", "");
        return r.isEmpty() ? null : r;
    }

    /**
     * 교시 글 → "1-3", "2,4" 같은 정리된 글. glued(붙여 쓴 숫자)면 연속 교시로 쪼갬. 못 읽으면 null
     */
    private static String periodsOf(String nums, boolean glued) {
        if (nums == null || nums.isEmpty()) return null;
        TreeSet<Integer> set = new TreeSet<>();
        if (glued) {
            List<Integer> split = splitConsecutive(nums);
            if (split == null) return null;
            set.addAll(split);
        } else {
            for (String part : nums.split(",")) {
                String[] range = part.split("[-~]");
                try {
                    int a = Integer.parseInt(range[0]);
                    int b = range.length > 1 && !range[1].isEmpty() ? Integer.parseInt(range[1]) : a;
                    if (a < 1 || b > 20 || b < a) return null;
                    for (int n = a; n <= b; n++) set.add(n);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return runs(set);
    }

    /** 붙여 쓴 교시 숫자 → 1씩 늘어나는 교시 ("123" → 1,2,3 / "101112" → 10,11,12 / "12" → 1,2). 안 되면 null */
    public static List<Integer> splitConsecutive(String digits) {
        if (digits == null || !digits.matches("\\d+")) return null;
        for (int firstLen = 1; firstLen <= 2 && firstLen <= digits.length(); firstLen++) {
            int first = Integer.parseInt(digits.substring(0, firstLen));
            if (first < 1 || first > 20) continue;
            List<Integer> out = new ArrayList<>(List.of(first));
            int pos = firstLen;
            while (pos < digits.length()) {
                String next = String.valueOf(out.get(out.size() - 1) + 1);
                if (!digits.startsWith(next, pos)) break;
                out.add(Integer.parseInt(next));
                pos += next.length();
            }
            if (pos == digits.length() && out.get(out.size() - 1) <= 20) return out;
        }
        return null;
    }

    private static String runs(TreeSet<Integer> nums) {
        List<String> runs = new ArrayList<>();
        Integer start = null, prev = null;
        for (int n : nums) {
            if (start == null) start = n;
            else if (n != prev + 1) { runs.add(start.equals(prev) ? String.valueOf(start) : start + "-" + prev); start = n; }
            prev = n;
        }
        if (start != null) runs.add(start.equals(prev) ? String.valueOf(start) : start + "-" + prev);
        return String.join(",", runs);
    }

    private static String hhmm(String t) {
        String[] p = t.split(":");
        return (p[0].length() == 1 ? "0" + p[0] : p[0]) + ":" + p[1];
    }
}
