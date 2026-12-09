package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.BoardLike;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface BoardLikeRepository extends JpaRepository<BoardLike, Long> {

    // 이미 있으면 0 (한 사람 한 번, 동시에 눌러도 유니크 키로 1줄)
    @Modifying
    @Query(value = "INSERT IGNORE INTO board_like (board_id, member_no, reg_date) VALUES (:boardId, :memberNo, :now)", nativeQuery = true)
    int insertIgnore(@Param("boardId") Long boardId, @Param("memberNo") Long memberNo, @Param("now") LocalDateTime now);

    @Modifying
    @Query("DELETE FROM BoardLike l WHERE l.boardId = :boardId AND l.memberNo = :memberNo")
    int deleteOne(@Param("boardId") Long boardId, @Param("memberNo") Long memberNo);

    boolean existsByBoardIdAndMemberNo(Long boardId, Long memberNo);

    // 목록에서 내가 공감한 글
    @Query("SELECT l.boardId FROM BoardLike l WHERE l.memberNo = :memberNo AND l.boardId IN :boardIds")
    List<Long> findLikedBoardIds(@Param("memberNo") Long memberNo, @Param("boardIds") Collection<Long> boardIds);

    @Query("SELECT l.boardId FROM BoardLike l WHERE l.memberNo = :memberNo")
    List<Long> findBoardIdsLikedBy(@Param("memberNo") Long memberNo);

    @Modifying
    @Query("DELETE FROM BoardLike l WHERE l.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);
}
