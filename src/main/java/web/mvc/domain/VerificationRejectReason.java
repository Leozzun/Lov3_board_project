package web.mvc.domain;

// 본인확인 거절 사유
public enum VerificationRejectReason {
    POSE_MISMATCH("포즈가 달라요"),
    FACE_NOT_VISIBLE("얼굴이 잘 보이지 않아요"),
    NOT_SAME_PERSON("프로필 사진과 같은 사람인지 확인하기 어려워요"),
    POOR_QUALITY("사진이 흐리거나 어두워요"),
    OTHER("기타");

    private final String label;

    VerificationRejectReason(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
