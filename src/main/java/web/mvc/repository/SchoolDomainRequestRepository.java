package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.SchoolDomainRequest;
import web.mvc.dto.school.SchoolRequestResDto;

import java.time.LocalDateTime;
import java.util.List;

public interface SchoolDomainRequestRepository extends JpaRepository<SchoolDomainRequest, Long> {

    boolean existsByDomainAndMemberNo(String domain, Long memberNo);

    // 가입 전(회원 없음) 요청: 처리 전인 같은 도메인이 이미 있는지
    boolean existsByDomainAndMemberNoIsNullAndStatus(String domain, String status);

    // 기간 안에 이 회원이 새로 요청한 수 (회원당 하루 제한)
    long countByMemberNoAndRegDateAfter(Long memberNo, LocalDateTime after);

    // 처리 전 요청을 도메인별로: 요청 수 많은 순 → 최근 순
    @Query("SELECT new web.mvc.dto.school.SchoolRequestResDto(r.domain, COUNT(r), MAX(r.regDate)) FROM SchoolDomainRequest r "
            + "WHERE r.status = 'PENDING' GROUP BY r.domain ORDER BY COUNT(r) DESC, MAX(r.regDate) DESC")
    List<SchoolRequestResDto> findPendingSummary();

    // 그 도메인의 처리 전 요청을 한 번에 처리
    @Modifying
    @Query("UPDATE SchoolDomainRequest r SET r.status = :status, r.handledDate = :now WHERE r.domain = :domain AND r.status = 'PENDING'")
    int handle(@Param("domain") String domain, @Param("status") String status, @Param("now") LocalDateTime now);

    // 탈퇴 시 그 회원의 요청 기록 삭제
    @Modifying
    @Query("DELETE FROM SchoolDomainRequest r WHERE r.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);

    // 보관 기간 (U8): 처리(연결·추가·무시) 후 cutoff보다 오래된 요청 (대기 중인 요청은 남김)
    @Modifying
    @Query("DELETE FROM SchoolDomainRequest r WHERE r.status <> 'PENDING' AND r.handledDate < :cutoff")
    int deleteHandledBefore(@Param("cutoff") LocalDateTime cutoff);
}
