package web.mvc.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableCourse;
import web.mvc.dto.timetable.CatalogCourseRow;

import java.util.Collection;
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

    // 시간대는 안 읽음 (목록 화면용)
    @Query("SELECT c FROM TimetableCourse c WHERE c.semester.timetableSemesterId IN :semesterIds ORDER BY c.timetableCourseId")
    List<TimetableCourse> findAllOfSemestersWithoutTimes(@Param("semesterIds") List<Long> semesterIds);

    // 과목 목록·자동완성. 누구를 세고 언제 보이는지는 CatalogRule. 관리자가 숨긴 과목은 빠짐
    // departmentKey: 우리 과 목록이면 값, 학교 전체 자동완성이면 null
    String CATALOG_FROM = "FROM TimetableCourse c JOIN c.semester s LEFT JOIN Member m ON m.memberNo = s.memberNo WHERE " + CatalogRule.SCOPE
            + "AND (:departmentKey IS NULL OR s.shareDepartmentKey = :departmentKey) AND c.courseKey IS NOT NULL " + CatalogRule.COUNTED;

    // 볼 수 있는 과목의 비교값 (관리자 등록분 먼저, 그다음 이름순). namePattern: LIKE 패턴 (! 로 이스케이프)
    @Query("SELECT c.courseKey " + CATALOG_FROM + "AND c.nameKey LIKE :namePattern ESCAPE '!' "
            + "AND NOT EXISTS (SELECT 1 FROM TimetableCatalogHidden h WHERE h.kind = 'COURSE' AND h.schoolId = s.shareSchoolId AND h.year = s.year AND h.term = s.term "
            + "AND h.departmentKey = '' AND h.contentKey = c.courseKey) GROUP BY c.courseKey " + CatalogRule.VISIBLE
            + "ORDER BY MAX(CASE WHEN s.memberNo IS NULL THEN 1 ELSE 0 END) DESC, MIN(c.nameKey), c.courseKey")
    List<String> findVisibleCourseKeys(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                       @Param("departmentKey") String departmentKey, @Param("viewer") Long viewer, @Param("namePattern") String namePattern, Pageable limit);

    // 지표: 회원 목록에 보이는 과목 (학교·과목마다 하나, 아무도 빼지 않고 셈). schoolId가 null이면 모든 학교
    @Query("SELECT s.shareSchoolId, c.courseKey FROM TimetableCourse c JOIN c.semester s LEFT JOIN Member m ON m.memberNo = s.memberNo "
            + "WHERE (:schoolId IS NULL OR s.shareSchoolId = :schoolId) AND s.shareSchoolId IS NOT NULL AND s.year = :year AND s.term = :term AND c.courseKey IS NOT NULL "
            + CatalogRule.COUNTED
            + "AND NOT EXISTS (SELECT 1 FROM TimetableCatalogHidden h WHERE h.kind = 'COURSE' AND h.schoolId = s.shareSchoolId AND h.year = s.year AND h.term = s.term "
            + "AND h.departmentKey = '' AND h.contentKey = c.courseKey) GROUP BY s.shareSchoolId, c.courseKey " + CatalogRule.VISIBLE)
    List<Object[]> findVisibleCoursesForStats(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term, @Param("viewer") Long viewer);

    // 지표: 그 학기 회원 과목을 넣은 방법별 개수 (Object[]: source, 개수). 학교는 회원의 지금 학교
    @Query("SELECT c.source, COUNT(c) FROM TimetableCourse c JOIN c.semester s JOIN Member m ON m.memberNo = s.memberNo "
            + "WHERE s.year = :year AND s.term = :term AND (:schoolId IS NULL OR m.school.schoolId = :schoolId) GROUP BY c.source")
    List<Object[]> countSourcesForStats(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term);

    // 그 과목들을 넣은 줄 전부 (이름 표기·교수·강의실·학점을 정할 때)
    @Query("SELECT new web.mvc.dto.timetable.CatalogCourseRow(c.courseKey, c.timetableCourseId, s.timetableSemesterId, s.memberNo, c.name, c.professor, c.room, c.credit) "
            + CATALOG_FROM + "AND c.courseKey IN :keys ORDER BY c.timetableCourseId")
    List<CatalogCourseRow> findCatalogRows(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                           @Param("departmentKey") String departmentKey, @Param("viewer") Long viewer, @Param("keys") List<String> keys);

    @Query("SELECT DISTINCT c FROM TimetableCourse c LEFT JOIN FETCH c.times WHERE c.timetableCourseId IN :courseIds")
    List<TimetableCourse> findAllWithTimes(@Param("courseIds") Collection<Long> courseIds);

    // 내 과목만 (남의 과목 번호면 없음 → 404)
    @Query("SELECT c FROM TimetableCourse c JOIN FETCH c.semester s WHERE c.timetableCourseId = :courseId AND s.memberNo = :memberNo")
    Optional<TimetableCourse> findMine(@Param("courseId") Long courseId, @Param("memberNo") Long memberNo);

    long countBySemesterTimetableSemesterId(Long semesterId);

    // 그 내용의 과목이 아직 있는지 (관리자 등록분을 고친 뒤 옛 숨김 기록을 남길지)
    @Query("SELECT COUNT(c) > 0 FROM TimetableCourse c JOIN c.semester s WHERE s.shareSchoolId = :schoolId AND s.year = :year AND s.term = :term AND c.courseKey = :key")
    boolean existsCourseKey(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term, @Param("key") String key);

    // 학점 계산기 (U4-3): 내 모든 학기 과목 + 학기 (시간대는 안 씀)
    @Query("SELECT c FROM TimetableCourse c JOIN FETCH c.semester s WHERE s.memberNo = :memberNo ORDER BY c.timetableCourseId")
    List<TimetableCourse> findAllOfMember(@Param("memberNo") Long memberNo);
}
