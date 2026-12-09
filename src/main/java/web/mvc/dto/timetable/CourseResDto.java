package web.mvc.dto.timetable;

import lombok.Getter;
import web.mvc.domain.TimetableCourse;

import java.math.BigDecimal;
import java.util.List;

// 과목 응답 (U4-1). overlapWith: 시간이 겹치는 같은 학기 다른 과목 번호 (경고용, 비어 있으면 겹침 없음)
@Getter
public class CourseResDto {

    private final Long courseId;
    private final String name;
    private final String professor;
    private final String room;
    private final BigDecimal credit;
    private final boolean major;
    private final int colorIndex;
    private final String source;
    private final List<CourseTimeDto> times;
    private final List<Long> overlapWith;

    public CourseResDto(TimetableCourse c, List<Long> overlapWith) {
        this.courseId = c.getTimetableCourseId();
        this.name = c.getName();
        this.professor = c.getProfessor();
        this.room = c.getRoom();
        this.credit = c.getCredit();
        this.major = c.isMajor();
        this.colorIndex = c.getColorIndex();
        this.source = c.getSource();
        this.times = c.getTimes().stream().map(t -> new CourseTimeDto(t.getDayOfWeek(), t.getStartTime(), t.getEndTime())).toList();
        this.overlapWith = overlapWith;
    }
}
