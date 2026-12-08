package web.mvc.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.Board;

import java.util.List;

public interface BoardRepository extends JpaRepository<Board, Long> {

    // includeSuspended: false면 이용 정지(SUSPENDED) 회원의 글은 빼고 조회 (관리자만 true)

    // 게시글 + 작성자 한번에 조회 (목록용, 페이징)
    @Query(value = "SELECT b FROM Board b JOIN FETCH b.member m " +
                   "WHERE (:includeSuspended = true OR m.status <> 'SUSPENDED')",
           countQuery = "SELECT COUNT(b) FROM Board b " +
                        "WHERE (:includeSuspended = true OR b.member.status <> 'SUSPENDED')")
    Page<Board> findAllWithMember(@Param("includeSuspended") boolean includeSuspended, Pageable pageable);

    // 제목 또는 내용으로 게시글 검색
    @Query("SELECT b FROM Board b JOIN FETCH b.member m " +
           "WHERE (b.title LIKE %:keyword% OR b.content LIKE %:keyword%) " +
           "AND (:includeSuspended = true OR m.status <> 'SUSPENDED')")
    List<Board> searchByKeyword(@Param("keyword") String keyword, @Param("includeSuspended") boolean includeSuspended);

    // 특정 회원의 게시글 목록 (최신순)
    List<Board> findByMember_MemberNoOrderByBoardIdDesc(Long memberNo);

    @Modifying
    @Query("DELETE FROM Board b WHERE b.member.memberNo = :memberNo")
    void deleteByMemberMemberNo(@Param("memberNo") Long memberNo);
}
