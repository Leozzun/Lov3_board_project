package web.mvc.dto.home;

import java.time.LocalDateTime;

/**
 * 홈 우리 학교 게시판 미리보기 (U6): 게시판 종류마다 한 줄 = 최신 글 1개 + 최근 24시간 새 글 수
 * - latest: 글이 없으면 null. 본문·작성자 상세(사진·학과 등)는 넣지 않음
 * - 익명 글(비밀 게시판 등)은 writer = null, anonymous = true → 작성자 정보가 응답에 없음
 */
public record BoardPreviewResDto(String boardType, Item latest, long newCount) {

    public record Item(Long boardId, String title, LocalDateTime regDate, boolean anonymous, String writer) {
    }
}
