package web.mvc.dto.timetable;

import java.time.LocalTime;

// 수업이 있는 시간대 (U4-2, 서버 안에서만). 요일·시작·끝만 있고 과목 이름·강의실·교수는 일부러 없음
public record BusySlot(int dayOfWeek, LocalTime start, LocalTime end) {
}
