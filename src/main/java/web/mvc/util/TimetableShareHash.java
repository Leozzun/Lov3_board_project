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

/**
 * 같은 시간표 판별 (시간표 공유, SPEC 7-6). 순수 함수
 * - (과목 이름, 강의실, 요일, 시작, 끝)만 봄. 교수·학점·전공·색·성적은 안 봄. 과목·시간대 순서도 무관
 * - 이름·강의실: 공백·대소문자·전각 차이 무시. 강의실이 다르면 다른 시간표 (분반일 수 있음)
 * - 같은 과목·강의실·요일에서 15분 이하로 붙은 시간대는 하나로 봄 (교시마다 따로 넣은 것과 한 번에 넣은 것이 같게)
 * - 시간 없는 과목(온라인)도 비교에 들어감
 * - 규칙을 바꾸면 VERSION을 올리고 저장된 해시를 다시 계산해야 함
 */
public final class TimetableShareHash {

    private TimetableShareHash() {
    }

    private static final String VERSION = "v1";
    private static final char FIELD = '\u001F';
    private static final char LINE = '\u001E';

    public record Course(String name, String room, List<Slot> times) {
    }

    public record Slot(int dayOfWeek, LocalTime start, LocalTime end) {
    }

    // 과목이 없으면 null
    public static String of(List<Course> courses) {
        if (courses == null || courses.isEmpty()) return null;
        // 이름+강의실이 같은 과목이 두 번 들어 있어도 시간대를 모아서 봄
        Map<String, List<CourseTimeDto>> times = new TreeMap<>();
        for (Course c : courses) {
            List<CourseTimeDto> list = times.computeIfAbsent(normalize(c.name()) + FIELD + normalize(c.room()), k -> new ArrayList<>());
            for (Slot s : c.times()) list.add(new CourseTimeDto(s.dayOfWeek(), s.start(), s.end()));
        }
        TreeSet<String> lines = new TreeSet<>();
        times.forEach((course, list) -> {
            if (list.isEmpty()) lines.add(course);
            for (CourseTimeDto t : TimetableDraftParser.mergeTimes(list, TimetableDraftParser.DEFAULT_MERGE_GAP_MINUTES)) {
                lines.add(course + FIELD + t.getDayOfWeek() + FIELD + minutes(t.getStartTime()) + FIELD + minutes(t.getEndTime()));
            }
        });
        return HashUtil.sha256(VERSION + LINE + String.join(String.valueOf(LINE), lines));
    }

    // 과목 이름·강의실 비교값: 전각·반각 통일, 공백·보이지 않는 글자 제거, 소문자. null은 빈 글
    public static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replaceAll("[\\s\\p{Z}\\p{Cc}\\p{Cf}]+", "").toLowerCase(Locale.ROOT);
    }

    private static int minutes(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }
}
