package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.BoardView;

import java.time.LocalDate;

public interface BoardViewRepository extends JpaRepository<BoardView, Long> {

    // 오늘 처음 보면 1, 이미 봤으면 0 (유니크 키: 글·회원·날짜)
    @Modifying
    @Query(value = "INSERT IGNORE INTO board_view (board_id, member_no, view_date) VALUES (:boardId, :memberNo, :today)", nativeQuery = true)
    int insertIgnore(@Param("boardId") Long boardId, @Param("memberNo") Long memberNo, @Param("today") LocalDate today);

    // 오늘 이전 기록 삭제 (매일 04:30)
    @Modifying
    @Query("DELETE FROM BoardView v WHERE v.viewDate < :today")
    int deleteBefore(@Param("today") LocalDate today);

    @Modifying
    @Query("DELETE FROM BoardView v WHERE v.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);
}
