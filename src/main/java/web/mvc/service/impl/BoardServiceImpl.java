package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.domain.Place;
import web.mvc.dto.board.BoardReqDto;
import web.mvc.dto.board.BoardResDto;
import web.mvc.exception.BoardException;
import web.mvc.exception.MemberException;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.service.BoardService;
import web.mvc.service.S3FileService;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class BoardServiceImpl implements BoardService {

    private final MemberRepository memberRepository;

    private final BoardRepository boardRepository;

    private final PlaceRepository placeRepository;

    private final S3FileService s3FileService;

    @Override
    public Page<BoardResDto> getAllBoards(int page, int size, boolean loggedIn, boolean admin) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "boardId"));

        return boardRepository.findAllWithMemberAndPlace(admin, pageable).map(b -> toResDto(b, loggedIn));
    }

    @Override
    public BoardResDto getBoard(Long boardId, boolean loggedIn, boolean admin) {

        // 없는 글과 정지 회원의 글은 똑같이 404 (숨긴 글이 있다는 것을 알리지 않음)
        Board board = boardRepository.findById(boardId)
                .filter(b -> admin || !Member.STATUS_SUSPENDED.equals(b.getMember().getStatus()))
                .orElseThrow(() -> new BoardException("글번호 없음", HttpStatus.NOT_FOUND));

        board.setViewCount(board.getViewCount() + 1);

        return toResDto(board, loggedIn);
    }

    @Override
    public List<BoardResDto> getMyBoards(Long memberNo) {
        return boardRepository.findByMember_MemberNoOrderByBoardIdDesc(memberNo).stream().map(b -> toResDto(b, true)).toList();
    }

    @Override
    public List<BoardResDto> searchBoards(String keyword, boolean loggedIn, boolean admin) {

        return boardRepository.searchByKeyword(keyword, admin).stream().map(b -> toResDto(b, loggedIn)).toList();
    }

    @Override
    public List<BoardResDto> getBoardsByPlace(Long placeId, boolean loggedIn, boolean admin) {

        return boardRepository.findByPlaceId(placeId, admin).stream().map(b -> toResDto(b, loggedIn)).toList();
    }

    @Override
    public BoardResDto addBoard(BoardReqDto boardReqDto, Long memberNo) {

        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원 번호 없음"));

        Place place = placeRepository.findById(boardReqDto.getPlaceId()).orElseThrow(() -> new BoardException("장소 없음"));

        Board board = new Board();

        board.setTitle(boardReqDto.getTitle());
        board.setContent(boardReqDto.getContent());
        board.setPlace(place);
        board.setMember(member);

        Board saved =  boardRepository.save(board);

        return toResDto(saved, true);
    }

    @Override
    public BoardResDto updateBoard(Long boardId, BoardReqDto boardReqDto, Long memberNo) {

        Board board = boardRepository.findById(boardId).orElseThrow(() -> new BoardException("보드 없음"));

        if(!board.getMember().getMemberNo().equals(memberNo)) {
            throw new BoardException("본인 게시글만 수정 가능");
        }

        board.setTitle(boardReqDto.getTitle());
        board.setContent(boardReqDto.getContent());

        return toResDto(board, true);
    }

    @Override
    public void deleteBoard(Long boardId, Long memberNo, String role) {

        Board board = boardRepository.findById(boardId).orElseThrow(() -> new BoardException("글번호 없음"));

        if(board.getMember().getMemberNo().equals(memberNo) || "ROLE_ADMIN".equals(role)) {
            boardRepository.delete(board);
        } else {
            throw new BoardException("권한 없음");
        }
    }

    // 게시글 응답 DTO 생성 (사진 키 → 서명 URL). 비로그인이면 작성자 사진은 내려주지 않으므로 URL도 만들지 않음
    private BoardResDto toResDto(Board board, boolean loggedIn) {
        List<String> writerPhotoUrls = loggedIn ? photoUrls(board.getMember()) : List.of();
        String placeImgUrl = s3FileService.getUrl(board.getPlace().getPlaceImg());
        return new BoardResDto(board, loggedIn, writerPhotoUrls, placeImgUrl);
    }

    private List<String> photoUrls(Member member) {
        return member.getPhotos().stream().map(p -> s3FileService.getUrl(p.getImageKey())).toList();
    }
}
