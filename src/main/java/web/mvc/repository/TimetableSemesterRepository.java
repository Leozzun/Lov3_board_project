package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableSemester;
import web.mvc.dto.timetable.BundleRow;

import java.util.List;
import java.util.Optional;

public interface TimetableSemesterRepository extends JpaRepository<TimetableSemester, Long> {

    // 이름으로 만드는 쿼리를 쓰지 않음: 회원 번호가 null이면 IS NULL로 바뀌어 관리자 등록분(member_no NULL)을 찾아옴.
    // 직접 적은 "= :memberNo"는 null이면 아무것도 안 나옴 (V44)
    @Query("SELECT s FROM TimetableSemester s WHERE s.memberNo = :memberNo AND s.year = :year AND s.term = :term")
    Optional<TimetableSemester> findByMemberNoAndYearAndTerm(@Param("memberNo") Long memberNo, @Param("year") int year, @Param("term") String term);

    @Query("SELECT COUNT(s) > 0 FROM TimetableSemester s WHERE s.memberNo = :memberNo AND s.year = :year AND s.term = :term")
    boolean existsByMemberNoAndYearAndTerm(@Param("memberNo") Long memberNo, @Param("year") int year, @Param("term") String term);

    // 내 학기 목록 + 학기마다 과목 수 (Object[]: 학기, 과목 수)
    @Query("SELECT s, COUNT(c) FROM TimetableSemester s LEFT JOIN TimetableCourse c ON c.semester = s "
            + "WHERE s.memberNo = :memberNo GROUP BY s")
    List<Object[]> findWithCourseCount(@Param("memberNo") Long memberNo);

    // 탈퇴: 내 시간표 전부 (과목·시간대는 DB FK ON DELETE CASCADE로 같이 삭제)
    @Modifying
    @Query("DELETE FROM TimetableSemester s WHERE s.memberNo = :memberNo")
    int deleteByMemberNo(@Param("memberNo") Long memberNo);

    // ── 우리 과 시간표·과목 목록 (V44·V46, SPEC 7-6) ──

    @Query("SELECT s FROM TimetableSemester s WHERE s.memberNo = :memberNo")
    List<TimetableSemester> findAllOfMember(@Param("memberNo") Long memberNo);

    // 숨긴 묶음이나 숨긴 과목이 든 시간표는 빠짐 (별칭 s)
    String BUNDLE_NOT_HIDDEN = "AND NOT EXISTS (SELECT 1 FROM TimetableCatalogHidden h WHERE h.kind = 'BUNDLE' AND h.schoolId = s.shareSchoolId AND h.year = s.year AND h.term = s.term "
            + "AND h.departmentKey = s.shareDepartmentKey AND h.contentKey = s.shareHash) "
            + "AND NOT EXISTS (SELECT 1 FROM TimetableCatalogHidden h, TimetableCourse hc WHERE hc.semester = s AND h.kind = 'COURSE' AND h.schoolId = s.shareSchoolId "
            + "AND h.year = s.year AND h.term = s.term AND h.departmentKey = '' AND h.contentKey = hc.courseKey) ";

    // 우리 과 시간표 묶음. 누구를 세고 언제 보이는지는 CatalogRule. 관리자가 숨긴 묶음이나 숨긴 과목이 들어 있는 시간표는 빠짐
    String BUNDLE_FROM = "FROM TimetableSemester s LEFT JOIN Member m ON m.memberNo = s.memberNo WHERE " + CatalogRule.SCOPE
            + "AND s.shareDepartmentKey = :departmentKey AND s.shareHash IS NOT NULL " + CatalogRule.COUNTED + BUNDLE_NOT_HIDDEN;

    // 볼 수 있는 묶음의 비교값
    @Query("SELECT s.shareHash " + BUNDLE_FROM + "GROUP BY s.shareHash " + CatalogRule.VISIBLE)
    List<String> findVisibleBundleKeys(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                       @Param("departmentKey") String departmentKey, @Param("viewer") Long viewer);

    @Query("SELECT s.shareHash " + BUNDLE_FROM + "AND s.shareHash = :key GROUP BY s.shareHash " + CatalogRule.VISIBLE)
    Optional<String> findVisibleBundleKey(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                          @Param("departmentKey") String departmentKey, @Param("viewer") Long viewer, @Param("key") String key);

    // 그 묶음에 들어간 학기들 (내용을 읽을 곳)
    @Query("SELECT new web.mvc.dto.timetable.BundleRow(s.shareHash, s.timetableSemesterId, s.memberNo, s.shareTitle) " + BUNDLE_FROM
            + "AND s.shareHash IN :keys ORDER BY s.timetableSemesterId")
    List<BundleRow> findBundleRows(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                   @Param("departmentKey") String departmentKey, @Param("viewer") Long viewer, @Param("keys") List<String> keys);

    // 매일 정리: 지난 학기의 목록 표시 지우기. 관리자 등록분(member_no NULL)은 건드리지 않음
    // pastTerms: year와 같은 해에서 이미 지난 학기 이름들
    @Modifying
    @Query("UPDATE TimetableSemester s SET s.shareSchoolId = NULL, s.shareDepartment = NULL, s.shareDepartmentKey = NULL, s.shareHash = NULL, s.shareKeyVersion = NULL "
            + "WHERE s.memberNo IS NOT NULL AND s.shareSchoolId IS NOT NULL AND (s.year < :year OR (s.year = :year AND s.term IN :pastTerms))")
    int clearPastShares(@Param("year") int year, @Param("pastTerms") List<String> pastTerms);

    // 비교값 규칙이 바뀌어 다시 계산할 회원·관리자 등록분
    @Query("SELECT DISTINCT s.memberNo FROM TimetableSemester s WHERE s.memberNo IS NOT NULL AND s.shareSchoolId IS NOT NULL "
            + "AND (s.shareKeyVersion IS NULL OR s.shareKeyVersion <> :version) ORDER BY s.memberNo")
    List<Long> findMembersWithOldKeys(@Param("version") int version);

    @Query("SELECT s.timetableSemesterId FROM TimetableSemester s WHERE s.memberNo IS NULL "
            + "AND (s.shareKeyVersion IS NULL OR s.shareKeyVersion <> :version) ORDER BY s.timetableSemesterId")
    List<Long> findAdminRowsWithOldKeys(@Param("version") int version);

    // 학교 학과 목록이 바뀐 뒤(합치기·추가·이름 바꾸기, U4-7): 그 학교에 표시가 있는 회원 / 관리자 등록분
    @Query("SELECT DISTINCT s.memberNo FROM TimetableSemester s WHERE s.memberNo IS NOT NULL AND s.shareSchoolId = :schoolId ORDER BY s.memberNo")
    List<Long> findMembersMarkedInSchool(@Param("schoolId") Long schoolId);

    @Query("SELECT s FROM TimetableSemester s WHERE s.memberNo IS NULL AND s.shareSchoolId = :schoolId")
    List<TimetableSemester> findAdminRowsOfSchool(@Param("schoolId") Long schoolId);

    // 지표: 회원 목록에 보이는 묶음 (학교·학과·내용마다 하나, 아무도 빼지 않고 셈). schoolId가 null이면 모든 학교
    @Query("SELECT s.shareSchoolId, s.shareDepartmentKey, s.shareHash FROM TimetableSemester s LEFT JOIN Member m ON m.memberNo = s.memberNo "
            + "WHERE (:schoolId IS NULL OR s.shareSchoolId = :schoolId) AND s.shareSchoolId IS NOT NULL AND s.year = :year AND s.term = :term AND s.shareHash IS NOT NULL "
            + CatalogRule.COUNTED + BUNDLE_NOT_HIDDEN + "GROUP BY s.shareSchoolId, s.shareDepartmentKey, s.shareHash " + CatalogRule.VISIBLE)
    List<Object[]> findVisibleBundlesForStats(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term, @Param("viewer") Long viewer);

    // ── 관리자 등록분 (member_no NULL, 5단계 관리자 시간표 탭) ──

    @Query("SELECT s FROM TimetableSemester s WHERE s.memberNo IS NULL AND s.shareSchoolId = :schoolId AND s.year = :year AND s.term = :term "
            + "AND s.shareDepartmentKey = :departmentKey ORDER BY s.shareTitle")
    List<TimetableSemester> findAdminRows(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                          @Param("departmentKey") String departmentKey);

    @Query("SELECT s FROM TimetableSemester s WHERE s.timetableSemesterId = :id AND s.memberNo IS NULL")
    Optional<TimetableSemester> findAdminRow(@Param("id") Long id);

    // 관리자가 등록한 학과 (화면의 학과 고르기)
    @Query("SELECT DISTINCT s.shareDepartment FROM TimetableSemester s WHERE s.memberNo IS NULL AND s.shareSchoolId = :schoolId AND s.year = :year AND s.term = :term "
            + "ORDER BY s.shareDepartment")
    List<String> findAdminDepartments(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term);

    // 그 내용의 묶음이 아직 있는지 (관리자 등록분을 고친 뒤 옛 숨김 기록을 남길지)
    @Query("SELECT COUNT(s) > 0 FROM TimetableSemester s WHERE s.shareSchoolId = :schoolId AND s.year = :year AND s.term = :term "
            + "AND s.shareDepartmentKey = :departmentKey AND s.shareHash = :hash")
    boolean existsBundle(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                         @Param("departmentKey") String departmentKey, @Param("hash") String hash);

    // 과목·시간대는 DB FK ON DELETE CASCADE로 같이 삭제
    @Modifying
    @Query("DELETE FROM TimetableSemester s WHERE s.timetableSemesterId = :id AND s.memberNo IS NULL")
    int deleteAdminRow(@Param("id") Long id);
}
