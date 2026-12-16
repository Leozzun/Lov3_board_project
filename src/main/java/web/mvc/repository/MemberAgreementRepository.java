package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MemberAgreement;

import java.time.LocalDateTime;
import java.util.List;

public interface MemberAgreementRepository extends JpaRepository<MemberAgreement, Long> {

    List<MemberAgreement> findByMember_MemberNo(Long memberNo);

    boolean existsByMember_MemberNoAndAgreementType(Long memberNo, String agreementType);

    @Modifying
    @Query("DELETE FROM MemberAgreement a WHERE a.member.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);

    // 보관 기간 (U8): cutoff보다 이전에 탈퇴한 회원의 동의 기록
    @Modifying
    @Query("DELETE FROM MemberAgreement a WHERE a.member.memberNo IN "
            + "(SELECT m.memberNo FROM Member m WHERE m.status = 'WITHDRAWN' AND m.withdrawDate < :cutoff)")
    int deleteOfWithdrawnBefore(@Param("cutoff") LocalDateTime cutoff);
}
