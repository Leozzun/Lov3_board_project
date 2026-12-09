package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableCourse;

import java.util.List;
import java.util.Optional;

public interface TimetableCourseRepository extends JpaRepository<TimetableCourse, Long> {

    // 한 학기의 과목 + 시간대 한 번에
    @Query("SELECT DISTINCT c FROM TimetableCourse c LEFT JOIN FETCH c.times WHERE c.semester.timetableSemesterId = :semesterId "
            + "ORDER BY c.timetableCourseId")
    List<TimetableCourse> findAllOfSemester(@Param("semesterId") Long semesterId);

    // 내 과목만 (남의 과목 번호면 없음 → 404)
    @Query("SELECT c FROM TimetableCourse c JOIN FETCH c.semester s WHERE c.timetableCourseId = :courseId AND s.memberNo = :memberNo")
    Optional<TimetableCourse> findMine(@Param("courseId") Long courseId, @Param("memberNo") Long memberNo);

    long countBySemesterTimetableSemesterId(Long semesterId);

    // 학점 계산기 (U4-3): 내 모든 학기 과목 + 학기 (시간대는 안 씀)
    @Query("SELECT c FROM TimetableCourse c JOIN FETCH c.semester s WHERE s.memberNo = :memberNo ORDER BY c.timetableCourseId")
    List<TimetableCourse> findAllOfMember(@Param("memberNo") Long memberNo);
}
