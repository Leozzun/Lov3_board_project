package web.mvc.dto.meeting;

import java.time.LocalDateTime;

/**
 * 내 신청 + 진행 단계 (SPEC 9-5-0): 1 신청 → 2 짝 찾는 중 → 3 매칭됨 → 4 오픈채팅 → 5 모임
 * 취소·만료면 step = 0, cancelReason에 이유 (USER / NO_MATCH / MEETING_CANCELED ...)
 */
public record MyMeetingResDto(Long applicationId, MeetingResDto meeting, String status, String cancelReason, int step,
                              Long matchId, String matchStatus, boolean leader, LocalDateTime linkDeadline,
                              boolean leaderAcked, String leaderName) {
    // leaderAcked: 대표가 대표 안내 창을 확인했는지 (U5-3, 대표 본인에게만 의미). leaderName: 대표 닉네임 (같은 매칭 사람에게만)
}
