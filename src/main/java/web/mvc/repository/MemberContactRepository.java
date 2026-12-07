package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MemberContact;

public interface MemberContactRepository extends JpaRepository<MemberContact, Long> {

    // 탈퇴
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("DELETE FROM MemberContact c WHERE c.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);
}
