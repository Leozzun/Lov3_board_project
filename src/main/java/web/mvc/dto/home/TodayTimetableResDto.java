package web.mvc.dto.home;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 홈 오늘 시간표 (U6, SPEC 10). 오늘(Asia/Seoul) 요일의 수업만, 시작 시각 순
 * - 학기는 날짜가 실제로 속한 학기(계절학기 포함, timetable.term.*). hasTimetable=false면 그 학기 시간표를 안 넣은 것
 * - 과목 이름·강의실·시간만 (교수·학점·성적은 넣지 않음). 지금·다음 수업은 화면이 응답의 now로 계산
 */
public record TodayTimetableResDto(LocalDate date, int dayOfWeek, int year, String term, boolean hasTimetable, List<Course> courses) {

    public record Course(Long courseId, String name, String room, LocalTime startTime, LocalTime endTime, int colorIndex) {
    }
}
