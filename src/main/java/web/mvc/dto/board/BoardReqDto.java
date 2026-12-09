package web.mvc.dto.board;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 게시글 등록 / 수정 요청 DTO. 게시판(scope·boardType)은 등록 때만 쓰고 수정 때는 무시
@Getter @Setter @NoArgsConstructor
public class BoardReqDto {

    private String title;          // 1~100자
    private String content;        // 1~2000자
    private String scope;          // SCHOOL(우리 학교) / ALL(전체, 기본)
    private String boardType;      // FREE(기본) / SECRET / INFO / MEETING_REVIEW. 전체는 FREE만
    private Boolean anonymous;     // 비밀 게시판은 항상 익명
    private Long schoolId;         // 관리자가 우리 학교 게시판에 쓸 때 고른 학교 (회원은 무시하고 내 학교)
}
