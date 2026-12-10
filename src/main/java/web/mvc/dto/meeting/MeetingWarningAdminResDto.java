package web.mvc.dto.meeting;

import java.time.LocalDateTime;

// 관리자 미팅 경고 목록 (U5-4): 회원, 이유, 횟수, 매칭, 받은 시각, 관리자 취소 시각. memberTotal = 그 회원의 지금 90일 누적, restrictedUntil = 지금 제한 끝
public record MeetingWarningAdminResDto(Long warningId, Long memberNo, String memberId, String memberName, String reason, int count,
                                        Long matchId, LocalDateTime regDate, LocalDateTime canceledDate,
                                        long memberTotal, LocalDateTime restrictedUntil) {
}
