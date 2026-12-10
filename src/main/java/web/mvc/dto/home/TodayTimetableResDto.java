package web.mvc.dto.home;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 홈 오늘 시간표 (U6, SPEC 10). 오늘(Asia/Seoul) 요일의 수업만, 시작 시각 순
 * - 학기는 날짜가 실제로 속한 학기(계절학기 포함, timetable.term.*). hasTimetable=false면 그 학기 시간표를 안 넣은 것
 * - 과목 이름·강의실·시간만 (교수·학점·성적은 넣지 않음). 지금·다음 수업은 화면이 응답의 now로 계산
 * - weekCourses: 그 학기 전체 과목 (PC 주간표). 자르지 않음 — 과목 수는 저장할 때 학기당 30개로 막음(TimetableServiceImpl.MAX_COURSES)
 */
public record TodayTimetableResDto(LocalDate date, int dayOfWeek, int year, String term, boolean hasTimetable, List<Course> courses,
                                   List<WeekCourse> weekCourses) {

    public record Course(Long courseId, String name, String room, LocalTime startTime, LocalTime endTime, int colorIndex) {
    }

    // 주간표 과목 (시간표 화면 WeekGrid와 같은 모양: courseId·name·room·colorIndex·times[dayOfWeek, startTime, endTime])
    public record WeekCourse(Long courseId, String name, String room, int colorIndex, List<Time> times) {
    }

    public record Time(int dayOfWeek, LocalTime startTime, LocalTime endTime) {
    }
}
