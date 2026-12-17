package web.mvc.dto.timetable;

// 목록 대상 시간표 한 묶음 (서버 안에서만). hash가 같은 시간표끼리, userCount = 쓰는 회원 수 (관리자 등록분은 안 셈)
public record ShareGroup(String hash, long userCount) {
}
