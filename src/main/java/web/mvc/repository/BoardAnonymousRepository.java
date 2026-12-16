package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import web.mvc.domain.BoardAnonymous;

import java.util.List;
import java.util.Optional;

public interface BoardAnonymousRepository extends JpaRepository<BoardAnonymous, Long> {

    Optional<BoardAnonymous> findByBoardIdAndMemberNo(Long boardId, Long memberNo);

    List<BoardAnonymous> findByBoardId(Long boardId);

    @Query("SELECT COALESCE(MAX(a.anonymousNo), 0) FROM BoardAnonymous a WHERE a.boardId = :boardId")
    int maxNo(@Param("boardId") Long boardId);

    // 탈퇴할 때 남의 글에 받은 익명 번호 (내 글은 글과 같이 삭제, U8)
    @Modifying
    @Query("DELETE FROM BoardAnonymous a WHERE a.memberNo = :memberNo")
    int deleteByMemberNo(@Param("memberNo") Long memberNo);

    // 보관 기간 (U8): 이미 탈퇴한 회원의 익명 번호 (예전 탈퇴분 정리)
    @Modifying
    @Query("DELETE FROM BoardAnonymous a WHERE a.memberNo IN (SELECT m.memberNo FROM Member m WHERE m.status = 'WITHDRAWN')")
    int deleteOfWithdrawn();
}
