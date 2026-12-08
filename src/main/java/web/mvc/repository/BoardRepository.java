package web.mvc.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.Board;

import java.time.LocalDateTime;
import java.util.List;

public interface BoardRepository extends JpaRepository<Board, Long> {

    // includeSuspended: false면 이용 정지(SUSPENDED) 회원의 글은 빼고 조회 (관리자만 true)
    // schoolId: null이면 전체 게시판(school_id IS NULL), 아니면 그 학교 게시판. 보이는 글만(ACTIVE)

    // 게시판 목록 + 작성자·학교 한번에 (페이징)
    @Query(value = "SELECT b FROM Board b JOIN FETCH b.member m LEFT JOIN FETCH b.school s " +
                   "WHERE b.status = 'ACTIVE' AND b.boardType = :boardType " +
                   "AND ((:schoolId IS NULL AND s IS NULL) OR s.schoolId = :schoolId) " +
                   "AND (:includeSuspended = true OR m.status <> 'SUSPENDED')",
           countQuery = "SELECT COUNT(b) FROM Board b JOIN b.member m LEFT JOIN b.school s " +
                        "WHERE b.status = 'ACTIVE' AND b.boardType = :boardType " +
                        "AND ((:schoolId IS NULL AND s IS NULL) OR s.schoolId = :schoolId) " +
                        "AND (:includeSuspended = true OR m.status <> 'SUSPENDED')")
    Page<Board> findList(@Param("schoolId") Long schoolId, @Param("boardType") String boardType,
                         @Param("includeSuspended") boolean includeSuspended, Pageable pageable);

    // 게시판 안에서 제목 또는 내용으로 검색
    @Query("SELECT b FROM Board b JOIN FETCH b.member m LEFT JOIN FETCH b.school s " +
           "WHERE b.status = 'ACTIVE' AND b.boardType = :boardType " +
           "AND ((:schoolId IS NULL AND s IS NULL) OR s.schoolId = :schoolId) " +
           "AND (b.title LIKE %:keyword% OR b.content LIKE %:keyword%) " +
           "AND (:includeSuspended = true OR m.status <> 'SUSPENDED') ORDER BY b.boardId DESC")
    List<Board> search(@Param("schoolId") Long schoolId, @Param("boardType") String boardType, @Param("keyword") String keyword,
                       @Param("includeSuspended") boolean includeSuspended, Pageable pageable);

    // 특정 회원의 게시글 목록 (최신순, 삭제한 글 제외 — 숨겨진 글·이전 학교 글은 보임)
    List<Board> findByMember_MemberNoAndStatusNotOrderByBoardIdDesc(Long memberNo, String status);

    // 삭제한 지 기간이 지난 글 완전 삭제 (BoardPurgeScheduler)
    @Modifying
    @Query("DELETE FROM Board b WHERE b.status = 'DELETED' AND b.deleteDate < :before")
    int purgeDeletedBefore(@Param("before") LocalDateTime before);

    // 탈퇴: 그 회원의 글 바로 완전 삭제
    @Modifying
    @Query("DELETE FROM Board b WHERE b.member.memberNo = :memberNo")
    void deleteByMemberMemberNo(@Param("memberNo") Long memberNo);
}
