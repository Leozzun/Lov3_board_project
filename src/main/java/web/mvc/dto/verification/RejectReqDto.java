package web.mvc.dto.verification;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 거절 요청: 사유 코드
// - 본인확인: VerificationRejectReason (POSE_MISMATCH, FACE_NOT_VISIBLE, NOT_SAME_PERSON, POOR_QUALITY, OTHER)
// - 사진 변경 확인: PhotoChangeRejectReason (NOT_SAME_PERSON, FACE_NOT_VISIBLE, NO_REFERENCE, OTHER)
@Getter @Setter @NoArgsConstructor
public class RejectReqDto {

    private String reason;
}
