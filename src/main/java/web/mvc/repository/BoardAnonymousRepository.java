package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.BoardAnonymous;

import java.util.List;
import java.util.Optional;

public interface BoardAnonymousRepository extends JpaRepository<BoardAnonymous, Long> {

    Optional<BoardAnonymous> findByBoardIdAndMemberNo(Long boardId, Long memberNo);

    List<BoardAnonymous> findByBoardId(Long boardId);

    @Query("SELECT COALESCE(MAX(a.anonymousNo), 0) FROM BoardAnonymous a WHERE a.boardId = :boardId")
    int maxNo(@Param("boardId") Long boardId);
}
