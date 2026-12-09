package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableCourseTime;
import web.mvc.dto.timetable.BusySlot;

import java.util.List;

public interface TimetableCourseTimeRepository extends JpaRepository<TimetableCourseTime, Long> {

    // 빈 시간 계산용 (U4-2): 그 회원·학기의 수업 시간대만. 과목 이름·강의실·교수는 SELECT하지 않음
    @Query("SELECT new web.mvc.dto.timetable.BusySlot(t.dayOfWeek, t.startTime, t.endTime) FROM TimetableCourseTime t "
            + "JOIN t.course c JOIN c.semester s WHERE s.memberNo = :memberNo AND s.year = :year AND s.term = :term")
    List<BusySlot> findBusySlots(@Param("memberNo") Long memberNo, @Param("year") int year, @Param("term") String term);
}
