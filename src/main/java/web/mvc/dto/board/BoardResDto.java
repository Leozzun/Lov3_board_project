package web.mvc.dto.board;

import lombok.Getter;
import web.mvc.domain.Board;
import web.mvc.dto.member.MemberProfileResDto;
import web.mvc.dto.member.MemberPublicResDto;
import web.mvc.dto.place.PlaceResDto;

import java.time.LocalDateTime;
import java.util.List;

// 게시글 응답 DTO
@Getter
public class BoardResDto {

    private Long boardId;
    private String title;
    private String content;
    private int viewCount;
    private MemberPublicResDto member; // 작성자 프로필 (로그인 사용자에게는 MemberProfileResDto)
    private PlaceResDto place;         // 연결된 장소 정보
    private LocalDateTime regDate;
    private LocalDateTime updateDate;

    // loggedIn: 보는 사람이 로그인했는지 (비로그인이면 공개 프로필만)
    // writerPhotoUrls, placeImgUrl: 서비스에서 만든 서명 URL (비로그인이면 작성자 사진은 빈 목록)
    public BoardResDto(Board board, boolean loggedIn, List<String> writerPhotoUrls, String placeImgUrl) {
        this.boardId = board.getBoardId();
        this.title = board.getTitle();
        this.content = board.getContent();
        this.viewCount = board.getViewCount();
        this.member = loggedIn ? new MemberProfileResDto(board.getMember(), writerPhotoUrls) : new MemberPublicResDto(board.getMember());
        this.place = new PlaceResDto(board.getPlace(), placeImgUrl);
        this.regDate = board.getRegDate();
        this.updateDate = board.getUpdateDate();
    }
}
