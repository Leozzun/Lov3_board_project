package web.mvc.dto.timetable;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;

// 과목 시간대 (요청·응답 공용). 요일 1=월 ~ 7=일, 시각 "HH:mm" (5분 단위)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class CourseTimeDto {

    private Integer dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
}
