package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import web.mvc.domain.MemberBlock;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MemberBlockRepository extends JpaRepository<MemberBlock, Long> {

    boolean existsByMemberNoAndBlocked_MemberNo(Long memberNo, Long blockedMemberNo);

    Optional<MemberBlock> findByMemberNoAndBlocked_MemberNo(Long memberNo, Long blockedMemberNo);

    @Query("SELECT b FROM MemberBlock b JOIN FETCH b.blocked WHERE b.memberNo = :memberNo ORDER BY b.regDate DESC")
    List<MemberBlock> findMine(@Param("memberNo") Long memberNo);

    // 매칭 후보 안의 차단 관계 [차단한 사람, 당한 사람]
    @Query("SELECT b.memberNo, b.blocked.memberNo FROM MemberBlock b WHERE b.memberNo IN :ids AND b.blocked.memberNo IN :ids")
    List<Object[]> findPairsWithin(@Param("ids") Collection<Long> ids);

    // 탈퇴할 때 그 회원이 한 차단·당한 차단 (U8)
    @Modifying
    @Query("DELETE FROM MemberBlock b WHERE b.memberNo = :memberNo OR b.blocked.memberNo = :memberNo")
    int deleteInvolving(@Param("memberNo") Long memberNo);

    // 보관 기간 (U8): 둘 중 한 명이라도 탈퇴한 차단 (예전 탈퇴분 정리)
    @Modifying
    @Query("DELETE FROM MemberBlock b WHERE b.memberNo IN (SELECT m.memberNo FROM Member m WHERE m.status = 'WITHDRAWN') OR b.blocked.memberNo IN (SELECT m.memberNo FROM Member m WHERE m.status = 'WITHDRAWN')")
    int deleteOfWithdrawn();
}
