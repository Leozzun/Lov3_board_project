package web.mvc.dto.timetable;

// 묶음에 들어가는 학기 하나 (서버 안에서만, 응답에 넣지 않음). memberNo가 null이면 관리자 등록분(title 있음)
public record BundleRow(String key, Long semesterId, Long memberNo, String title) {

    public boolean admin() {
        return memberNo == null;
    }
}
