package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.BoardCommentLike;

import java.time.LocalDateTime;
import java.util.List;

public interface BoardCommentLikeRepository extends JpaRepository<BoardCommentLike, Long> {

    @Modifying
    @Query(value = "INSERT IGNORE INTO board_comment_like (board_comment_id, member_no, reg_date) VALUES (:commentId, :memberNo, :now)", nativeQuery = true)
    int insertIgnore(@Param("commentId") Long commentId, @Param("memberNo") Long memberNo, @Param("now") LocalDateTime now);

    @Modifying
    @Query("DELETE FROM BoardCommentLike l WHERE l.boardCommentId = :commentId AND l.memberNo = :memberNo")
    int deleteOne(@Param("commentId") Long commentId, @Param("memberNo") Long memberNo);

    // 글의 댓글 중 내가 공감한 댓글
    @Query(value = "SELECT l.board_comment_id FROM board_comment_like l JOIN board_comment c ON c.board_comment_id = l.board_comment_id " +
                   "WHERE c.board_id = :boardId AND l.member_no = :memberNo", nativeQuery = true)
    List<Long> findLikedCommentIds(@Param("boardId") Long boardId, @Param("memberNo") Long memberNo);

    @Query("SELECT l.boardCommentId FROM BoardCommentLike l WHERE l.memberNo = :memberNo")
    List<Long> findCommentIdsLikedBy(@Param("memberNo") Long memberNo);

    @Modifying
    @Query("DELETE FROM BoardCommentLike l WHERE l.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);
}
