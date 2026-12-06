package web.mvc.service;

import org.springframework.data.domain.Page;
import web.mvc.dto.board.BoardReqDto;
import web.mvc.dto.board.BoardResDto;

import java.util.List;

public interface BoardService {

    // admin: 보는 사람이 관리자면 이용 정지 회원의 글도 보여줌 (그 외에는 숨김)
    Page<BoardResDto> getAllBoards(int page, int size, boolean loggedIn, boolean admin);

    BoardResDto getBoard(Long boardId, boolean loggedIn, boolean admin);

    List<BoardResDto> getMyBoards(Long memberNo);

    List<BoardResDto> searchBoards(String keyword, boolean loggedIn, boolean admin);

    List<BoardResDto> getBoardsByPlace(Long placeId, boolean loggedIn, boolean admin);

    BoardResDto addBoard(BoardReqDto boardReqDto, Long memberNo);

    BoardResDto updateBoard(Long boardId, BoardReqDto boardReqDto, Long memberNo);

    void deleteBoard(Long boardId, Long memberNo, String role);
}
