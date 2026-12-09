package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.BoardComment;

import java.time.LocalDateTime;
import java.util.List;

public interface BoardCommentRepository extends JpaRepository<BoardComment, Long> {

    // 글의 댓글 전부 (작성자 한번에, 오래된 순). 화면에 낼지는 서비스에서 상태로 거름
    @Query("SELECT c FROM BoardComment c JOIN FETCH c.member WHERE c.board.boardId = :boardId ORDER BY c.boardCommentId")
    List<BoardComment> findAllOfBoard(@Param("boardId") Long boardId);

    boolean existsByParentBoardCommentId(Long parentBoardCommentId);

    @Modifying
    @Query("UPDATE BoardComment c SET c.likeCount = c.likeCount + :delta WHERE c.boardCommentId = :commentId")
    void addLikeCount(@Param("commentId") Long commentId, @Param("delta") int delta);

    @Query("SELECT c.likeCount FROM BoardComment c WHERE c.boardCommentId = :commentId")
    int likeCountOf(@Param("commentId") Long commentId);

    @Modifying
    @Query(value = "UPDATE board_comment c SET c.like_count = (SELECT COUNT(*) FROM board_comment_like l WHERE l.board_comment_id = c.board_comment_id) " +
                   "WHERE c.board_comment_id IN (:commentIds)", nativeQuery = true)
    void recountLikes(@Param("commentIds") List<Long> commentIds);

    // 보이는 댓글 수 (글의 comment_count 다시 계산)
    long countByBoard_BoardIdAndStatus(Long boardId, String status);

    // ---------- 30일 지난 삭제 댓글 정리 (BoardPurgeScheduler) ----------

    // 1) 답글이 없는 삭제 댓글은 완전 삭제 (답글 먼저 지워지므로 두 번 부르면 부모까지 정리됨)
    @Modifying
    @Query(value = "DELETE c FROM board_comment c LEFT JOIN board_comment r ON r.parent_board_comment_id = c.board_comment_id " +
                   "WHERE c.status = 'DELETED' AND c.delete_date < :before AND r.board_comment_id IS NULL", nativeQuery = true)
    int purgeDeletedWithoutReplies(@Param("before") LocalDateTime before);

    // 2) 답글이 남아 있는 삭제 댓글은 내용만 비움 ("삭제된 댓글" 자리)
    @Modifying
    @Query("UPDATE BoardComment c SET c.content = '' WHERE c.status = 'DELETED' AND c.deleteDate < :before AND c.content <> ''")
    int blankDeletedBefore(@Param("before") LocalDateTime before);

    // ---------- 탈퇴 ----------

    // 그 회원이 댓글을 단 글 (댓글 수 다시 계산용)
    @Query("SELECT DISTINCT c.board.boardId FROM BoardComment c WHERE c.member.memberNo = :memberNo")
    List<Long> findBoardIdsCommentedBy(@Param("memberNo") Long memberNo);

    // 답글이 없는 그 회원의 댓글은 완전 삭제 (답글이 먼저라서 두 번 부름)
    @Modifying
    @Query(value = "DELETE c FROM board_comment c LEFT JOIN board_comment r ON r.parent_board_comment_id = c.board_comment_id " +
                   "WHERE c.member_no = :memberNo AND r.board_comment_id IS NULL", nativeQuery = true)
    int deleteWithoutRepliesOf(@Param("memberNo") Long memberNo);

    // 남은 것(다른 사람 답글이 달린 내 댓글)은 내용을 비우고 "삭제된 댓글" 자리로
    @Modifying
    @Query("UPDATE BoardComment c SET c.content = '', c.status = 'DELETED', c.deleteDate = :now WHERE c.member.memberNo = :memberNo")
    int blankAllOf(@Param("memberNo") Long memberNo, @Param("now") LocalDateTime now);
}
