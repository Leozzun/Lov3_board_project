package web.mvc.dto.report;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 익명 작성자 확인 (신고된 익명 글·댓글만). 사유는 필수, 열람 기록에 남음
@Getter @Setter @NoArgsConstructor
public class AnonymousRevealReqDto {

    private String targetType;           // BOARD / COMMENT
    private Long targetId;
    private String reason;               // 500자 이하
}
