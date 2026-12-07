package web.mvc.domain;

// 본인확인 포즈 (전면 카메라는 좌우가 뒤집혀 보이므로 좌우 구분 없음)
public enum VerificationPose {
    V_SIGN("브이"),
    THUMBS_UP("엄지척"),
    THREE_FINGERS("손가락 세 개 펴기"),
    OPEN_PALM("손바닥 보이기"),
    POINT_CHEEK("볼 가리키기"),
    TOUCH_EAR("귀 만지기"),
    FIST_ON_CHIN("턱에 주먹 대기"),
    HAND_HEART("손으로 하트");

    private final String label;

    VerificationPose(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
