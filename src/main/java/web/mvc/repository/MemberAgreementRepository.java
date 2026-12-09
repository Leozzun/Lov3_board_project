package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MemberAgreement;

import java.util.List;

public interface MemberAgreementRepository extends JpaRepository<MemberAgreement, Long> {

    List<MemberAgreement> findByMember_MemberNo(Long memberNo);

    boolean existsByMember_MemberNoAndAgreementType(Long memberNo, String agreementType);

    @Modifying
    @Query("DELETE FROM MemberAgreement a WHERE a.member.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);
}
