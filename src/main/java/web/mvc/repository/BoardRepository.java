package web.mvc.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.Board;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BoardRepository extends JpaRepository<Board, Long> {

    // includeSuspended: false면 이용 정지(SUSPENDED) 회원의 글은 빼고 조회 (관리자만 true)
    // schoolId: null이면 전체 게시판(school_id IS NULL), 아니면 그 학교 게시판. 보이는 글만(ACTIVE), 관리자는 숨긴 글(HIDDEN)도

    // 게시판 목록 + 작성자·학교 한번에 (페이징)
    @Query(value = "SELECT b FROM Board b JOIN FETCH b.member m LEFT JOIN FETCH b.school s " +
                   "WHERE (b.status = 'ACTIVE' OR (:includeHidden = true AND b.status = 'HIDDEN')) AND b.boardType = :boardType " +
                   "AND ((:schoolId IS NULL AND s IS NULL) OR s.schoolId = :schoolId) " +
                   "AND (:includeSuspended = true OR m.status <> 'SUSPENDED')",
           countQuery = "SELECT COUNT(b) FROM Board b JOIN b.member m LEFT JOIN b.school s " +
                        "WHERE (b.status = 'ACTIVE' OR (:includeHidden = true AND b.status = 'HIDDEN')) AND b.boardType = :boardType " +
                        "AND ((:schoolId IS NULL AND s IS NULL) OR s.schoolId = :schoolId) " +
                        "AND (:includeSuspended = true OR m.status <> 'SUSPENDED')")
    Page<Board> findList(@Param("schoolId") Long schoolId, @Param("boardType") String boardType,
                         @Param("includeSuspended") boolean includeSuspended, @Param("includeHidden") boolean includeHidden, Pageable pageable);

    // 홈 게시판 미리보기 (U6) ①: 종류별 최신 글 번호 + since 이후 새 글 수를 한 번에 (종류 수와 상관없이 쿼리 1번, 인덱스 idx_board_list)
    // 보이는 글만, 정지 회원 글 제외 (목록과 같은 규칙). 행 = [boardType, MAX(boardId), 새 글 수]
    @Query("SELECT b.boardType, MAX(b.boardId), SUM(CASE WHEN b.regDate >= :since THEN 1 ELSE 0 END) FROM Board b JOIN b.member m " +
           "WHERE b.school.schoolId = :schoolId AND b.status = 'ACTIVE' AND m.status <> 'SUSPENDED' GROUP BY b.boardType")
    List<Object[]> summarizeSchool(@Param("schoolId") Long schoolId, @Param("since") LocalDateTime since);

    // 홈 게시판 미리보기 (U6) ②: ①의 글들을 작성자와 함께 한 번에
    @Query("SELECT b FROM Board b JOIN FETCH b.member WHERE b.boardId IN :ids")
    List<Board> findWithMemberByIdIn(@Param("ids") Collection<Long> ids);

    // 게시판 안에서 제목 또는 내용으로 검색
    @Query("SELECT b FROM Board b JOIN FETCH b.member m LEFT JOIN FETCH b.school s " +
           "WHERE (b.status = 'ACTIVE' OR (:includeHidden = true AND b.status = 'HIDDEN')) AND b.boardType = :boardType " +
           "AND ((:schoolId IS NULL AND s IS NULL) OR s.schoolId = :schoolId) " +
           "AND (b.title LIKE %:keyword% OR b.content LIKE %:keyword%) " +
           "AND (:includeSuspended = true OR m.status <> 'SUSPENDED') ORDER BY b.boardId DESC")
    List<Board> search(@Param("schoolId") Long schoolId, @Param("boardType") String boardType, @Param("keyword") String keyword,
                       @Param("includeSuspended") boolean includeSuspended, @Param("includeHidden") boolean includeHidden, Pageable pageable);

    // 댓글을 달 때 글 행 잠금 (댓글 수·익명 번호)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Board b WHERE b.boardId = :boardId")
    Optional<Board> findByIdForUpdate(@Param("boardId") Long boardId);

    // 탈퇴한 회원이 댓글을 달았던 글들의 댓글 수 다시 계산
    @Modifying
    @Query(value = "UPDATE board b SET b.comment_count = (SELECT COUNT(*) FROM board_comment c WHERE c.board_id = b.board_id AND c.status = 'ACTIVE') " +
                   "WHERE b.board_id IN (:boardIds)", nativeQuery = true)
    void recountComments(@Param("boardIds") List<Long> boardIds);

    // 인기글 (U3-3): 기간 안의 보이는 글을 점수(공감·댓글·조회 가중치) 높은 순으로. schoolId가 null이면 전체 자유, 아니면 그 학교 모든 종류
    @Query("SELECT b FROM Board b JOIN FETCH b.member m LEFT JOIN FETCH b.school s " +
           "WHERE b.status = 'ACTIVE' AND b.regDate >= :since AND m.status <> 'SUSPENDED' " +
           "AND ((:schoolId IS NULL AND s IS NULL AND b.boardType = 'FREE') OR s.schoolId = :schoolId) " +
           // 가중치는 소수(조회수 0.1)라서 정수 컬럼 타입으로 추론되지 않게 CAST
           "ORDER BY (b.likeCount * CAST(:likeWeight AS Double) + b.commentCount * CAST(:commentWeight AS Double) " +
           "+ b.viewCount * CAST(:viewWeight AS Double)) DESC, b.boardId DESC")
    List<Board> findPopular(@Param("schoolId") Long schoolId, @Param("since") LocalDateTime since,
                            @Param("likeWeight") double likeWeight, @Param("commentWeight") double commentWeight,
                            @Param("viewWeight") double viewWeight, Pageable pageable);

    @Modifying
    @Query("UPDATE Board b SET b.likeCount = b.likeCount + :delta WHERE b.boardId = :boardId")
    void addLikeCount(@Param("boardId") Long boardId, @Param("delta") int delta);

    @Modifying
    @Query("UPDATE Board b SET b.viewCount = b.viewCount + 1 WHERE b.boardId = :boardId")
    void addViewCount(@Param("boardId") Long boardId);

    @Query("SELECT b.likeCount FROM Board b WHERE b.boardId = :boardId")
    int likeCountOf(@Param("boardId") Long boardId);

    // 탈퇴한 회원이 공감했던 글들의 공감 수 다시 계산
    @Modifying
    @Query(value = "UPDATE board b SET b.like_count = (SELECT COUNT(*) FROM board_like l WHERE l.board_id = b.board_id) WHERE b.board_id IN (:boardIds)", nativeQuery = true)
    void recountLikes(@Param("boardIds") List<Long> boardIds);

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
