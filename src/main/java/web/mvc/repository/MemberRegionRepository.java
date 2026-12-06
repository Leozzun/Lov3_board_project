package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MemberRegion;

public interface MemberRegionRepository extends JpaRepository<MemberRegion, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("DELETE FROM MemberRegion r WHERE r.member.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);
}
