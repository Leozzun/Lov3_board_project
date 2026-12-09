package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;

// 과목 시간대 (U4-1). 요일 1=월 ~ 7=일, 5분 단위. 빈 시간 계산(U4-2)은 이 표만 읽음 (과목 내용은 안 꺼냄)
@Entity
@Table(name = "timetable_course_time")
@Getter @Setter @NoArgsConstructor
public class TimetableCourseTime {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "timetable_course_time_id")
    private Long timetableCourseTimeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "timetable_course_id", nullable = false)
    private TimetableCourse course;

    @Column(name = "day_of_week", nullable = false)
    private int dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;
}
