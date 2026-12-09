package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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
}
