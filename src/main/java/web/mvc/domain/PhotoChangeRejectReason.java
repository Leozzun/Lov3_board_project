package web.mvc.domain;

// 대표 사진 변경 확인 거절 사유 (거절하면 본인확인 배지 해제)
public enum PhotoChangeRejectReason {
    NOT_SAME_PERSON("승인 때 사진과 같은 사람으로 보기 어려워요"),
    FACE_NOT_VISIBLE("새 대표 사진에서 얼굴이 잘 보이지 않아요"),
    NO_REFERENCE("비교할 수 있는 승인 때 사진이 없어요"),
    OTHER("기타");

    private final String label;

    PhotoChangeRejectReason(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
