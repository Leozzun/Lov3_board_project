package web.mvc.dto.verification;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 본인확인 거절 요청: 사유 코드 (POSE_MISMATCH, FACE_NOT_VISIBLE, NOT_SAME_PERSON, POOR_QUALITY, OTHER)
@Getter @Setter @NoArgsConstructor
public class RejectReqDto {

    private String reason;
}
