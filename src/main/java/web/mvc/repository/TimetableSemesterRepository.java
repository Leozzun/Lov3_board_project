package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableSemester;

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
}
