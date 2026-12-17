package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableSemester;
import web.mvc.dto.timetable.ShareGroup;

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

    // 목록 대상: 표시가 있고, 숨기지 않았고, 활동 중인 회원 것이거나 관리자 등록분. 같은 시간표(해시)끼리 묶음
    // COUNT(memberNo)는 NULL을 세지 않으므로 관리자 등록분은 사용 인원에 안 들어감
    String SHARE_GROUP = "SELECT new web.mvc.dto.timetable.ShareGroup(s.shareHash, COUNT(s.memberNo), MIN(s.timetableSemesterId), "
            + "MIN(CASE WHEN s.memberNo IS NULL THEN s.timetableSemesterId END)) FROM TimetableSemester s "
            + "LEFT JOIN Member m ON m.memberNo = s.memberNo "
            + "WHERE s.shareSchoolId = :schoolId AND s.year = :year AND s.term = :term AND s.shareDepartmentKey = :departmentKey "
            + "AND s.shareHash IS NOT NULL AND (s.memberNo IS NULL OR m.status = 'ACTIVE') "
            + "AND NOT EXISTS (SELECT 1 FROM TimetableCatalogHidden h WHERE h.kind = 'BUNDLE' AND h.schoolId = s.shareSchoolId AND h.year = s.year AND h.term = s.term "
            + "AND h.departmentKey = s.shareDepartmentKey AND h.contentKey = s.shareHash) ";

    @Query(SHARE_GROUP + "GROUP BY s.shareHash")
    List<ShareGroup> findShareGroups(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                     @Param("departmentKey") String departmentKey);

    // 묶음 하나 (조건은 목록과 같음)
    @Query(SHARE_GROUP + "AND s.shareHash = :hash GROUP BY s.shareHash")
    Optional<ShareGroup> findShareGroup(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                        @Param("departmentKey") String departmentKey, @Param("hash") String hash);

    // 관리자 등록분 제목 (Object[]: 해시, 제목)
    @Query("SELECT s.shareHash, s.shareTitle FROM TimetableSemester s WHERE s.memberNo IS NULL AND s.shareSchoolId = :schoolId AND s.year = :year "
            + "AND s.term = :term AND s.shareDepartmentKey = :departmentKey AND s.shareHash IS NOT NULL ORDER BY s.shareTitle")
    List<Object[]> findAdminTitles(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                   @Param("departmentKey") String departmentKey);

    // 학교 변경: 내 모든 학기의 목록 표시 지우기
    @Modifying
    @Query("UPDATE TimetableSemester s SET s.shareSchoolId = NULL, s.shareDepartment = NULL, s.shareDepartmentKey = NULL, s.shareHash = NULL, s.shareKeyVersion = NULL "
            + "WHERE s.memberNo = :memberNo AND s.shareSchoolId IS NOT NULL")
    int clearShareOfMember(@Param("memberNo") Long memberNo);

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
}
