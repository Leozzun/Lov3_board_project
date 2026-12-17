package web.mvc.dto.timetable;

/**
 * 목록 대상 시간표 한 묶음 (서버 안에서만, 응답에 넣지 않음). hash가 같은 시간표끼리
 * userCount: 쓰는 회원 수 (관리자 등록분은 안 셈), semesterId: 내용을 읽을 학기, adminSemesterId: 관리자 등록분이 있으면 그 학기(없으면 null, 있으면 이쪽 내용을 씀)
 */
public record ShareGroup(String hash, long userCount, Long semesterId, Long adminSemesterId) {

    public Long contentSemesterId() {
        return adminSemesterId != null ? adminSemesterId : semesterId;
    }
}
