package web.mvc.ai;

// AI 기능 = Lambda task. 하루 제한은 ai.limit.* 설정
public enum AiFeature {
    PLACE_EXTRACT("place_extract"),     // 7단계 관리자 장소 추출
    SAFETY_CHECK("safety_check"),       // 9단계 안전 검사
    SELFIE_SCREEN("selfie_screen"),     // 9단계 본인확인 셀카·사진 변경 1차 선별
    GROUP_INTRO("group_intro"),         // 10단계 매칭 그룹 소개
    TIMETABLE_TEXT("timetable_parse"),  // U4-4 시간표 글 붙여넣기 정리 (Lambda mode "text")
    TIMETABLE_IMAGE("timetable_parse"); // U4-5 시간표 사진 인식 (같은 task, mode "image", 한도는 글과 따로)

    private final String task;

    AiFeature(String task) {
        this.task = task;
    }

    public String getTask() {
        return task;
    }
}
