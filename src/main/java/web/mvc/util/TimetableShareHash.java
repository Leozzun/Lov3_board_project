package web.mvc.util;

import web.mvc.dto.timetable.CourseTimeDto;

import java.text.Normalizer;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * 같은 시간표(of)·같은 과목(courseKey) 판별 (우리 과 시간표·과목 목록, SPEC 7-6). 순수 함수
 * - (과목 이름, 요일, 시작, 끝)만 봄. 강의실·교수·학점·전공·색·성적은 안 봄. 과목·시간대 순서도 무관
 * - 이름: 공백·대소문자·전각 차이 무시
 * - 같은 과목·요일에서 15분 이하로 붙은 시간대는 하나로 봄 (교시마다 따로 넣은 것과 한 번에 넣은 것이 같게)
 * - 시간 없는 과목(온라인)도 비교에 들어감
 * - 규칙(여기나 DepartmentKey·DepartmentKeyService)을 바꾸면 VERSION을 하나 올림 → 배포 뒤 서버가 켜질 때 저장된 값을 다시 계산 (TimetableKeyScheduler)
 *   1: 강의실까지 비교 (배포된 적 없음), 2: 강의실을 뺌 (2026-12-18), 3: 학과 비교값을 학교 학과 목록 기준으로 (U4-7, DepartmentKeyService)
 */
public final class TimetableShareHash {

    private TimetableShareHash() {
    }

    public static final int VERSION = 3;
    static final int NAME_KEY_MAX = 60;      // timetable_course.name_key
    private static final Pattern BLANK = Pattern.compile("[\\s\\p{Z}\\p{Cc}\\p{Cf}]+");
    private static final char FIELD = '\u001F';
    private static final char LINE = '\u001E';

    public record Course(String name, List<Slot> times) {
    }

    public record Slot(int dayOfWeek, LocalTime start, LocalTime end) {
    }

    // 과목이 없으면 null
    public static String of(List<Course> courses) {
        if (courses == null || courses.isEmpty()) return null;
        // 이름이 같은 과목이 두 번 들어 있어도 시간대를 모아서 봄
        Map<String, List<CourseTimeDto>> times = new TreeMap<>();
        for (Course c : courses) {
            List<CourseTimeDto> list = times.computeIfAbsent(normalize(c.name()), k -> new ArrayList<>());
            for (Slot s : c.times()) list.add(new CourseTimeDto(s.dayOfWeek(), s.start(), s.end()));
        }
        TreeSet<String> lines = new TreeSet<>();
        times.forEach((course, list) -> {
            if (list.isEmpty()) lines.add(course);
            for (CourseTimeDto t : TimetableDraftParser.mergeTimes(list, TimetableDraftParser.DEFAULT_MERGE_GAP_MINUTES)) {
                lines.add(course + FIELD + t.getDayOfWeek() + FIELD + minutes(t.getStartTime()) + FIELD + minutes(t.getEndTime()));
            }
        });
        return HashUtil.sha256("v" + VERSION + LINE + String.join(String.valueOf(LINE), lines));
    }

    // 과목 하나의 비교값 (이름+시간). 과목 하나짜리 시간표와 같은 값
    public static String courseKey(Course course) {
        return of(List.of(course));
    }

    // 검색용 과목 이름. 전각을 풀면 길어질 수 있어 칸에 맞춰 자름
    public static String nameKey(String name) {
        String key = normalize(name);
        return key.codePointCount(0, key.length()) <= NAME_KEY_MAX ? key : key.substring(0, key.offsetByCodePoints(0, NAME_KEY_MAX));
    }

    // 과목 이름·강의실·교수 비교값: 전각·반각 통일, 공백·보이지 않는 글자 제거, 소문자. null은 빈 글
    public static String normalize(String value) {
        if (value == null) return "";
        return BLANK.matcher(Normalizer.normalize(value, Normalizer.Form.NFKC)).replaceAll("").toLowerCase(Locale.ROOT);
    }

    private static int minutes(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }
}
