package web.mvc.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    // 성적이 있는 과목 수
    @Query("SELECT COUNT(c.grade) FROM TimetableCourse c WHERE c.semester.timetableSemesterId = :semesterId")
    long countGrades(@Param("semesterId") Long semesterId);

    // 덮어쓰기 전에 과목 행을 잠금 (세는 동안 성적이 바뀌지 않게)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM TimetableCourse c WHERE c.semester.timetableSemesterId = :semesterId")
    List<TimetableCourse> lockAllOfSemester(@Param("semesterId") Long semesterId);

    // 여러 학기의 과목 + 시간대 한 번에 (우리 과 시간표 목록)
    @Query("SELECT DISTINCT c FROM TimetableCourse c LEFT JOIN FETCH c.times WHERE c.semester.timetableSemesterId IN :semesterIds "
            + "ORDER BY c.timetableCourseId")
    List<TimetableCourse> findAllOfSemesters(@Param("semesterIds") List<Long> semesterIds);

    // 내 과목만 (남의 과목 번호면 없음 → 404)
    @Query("SELECT c FROM TimetableCourse c JOIN FETCH c.semester s WHERE c.timetableCourseId = :courseId AND s.memberNo = :memberNo")
    Optional<TimetableCourse> findMine(@Param("courseId") Long courseId, @Param("memberNo") Long memberNo);

    long countBySemesterTimetableSemesterId(Long semesterId);

    // 학점 계산기 (U4-3): 내 모든 학기 과목 + 학기 (시간대는 안 씀)
    @Query("SELECT c FROM TimetableCourse c JOIN FETCH c.semester s WHERE s.memberNo = :memberNo ORDER BY c.timetableCourseId")
    List<TimetableCourse> findAllOfMember(@Param("memberNo") Long memberNo);
}
