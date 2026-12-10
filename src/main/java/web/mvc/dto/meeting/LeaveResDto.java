package web.mvc.dto.meeting;

// 참가자 매칭 취소 결과 (U5-4): 24시간 안 취소라 경고가 쌓였는지
public record LeaveResDto(boolean warned) {
}
