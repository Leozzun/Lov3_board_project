package web.mvc.dto.meeting;

import web.mvc.dto.member.MemberProfileResDto;

import java.time.LocalDateTime;
import java.util.List;

// 매칭 결과 (같은 매칭의 2×N명만 볼 수 있음, SPEC 9-5)
public record MatchResDto(Long matchId, MeetingResDto meeting, String status, Long leaderMemberNo, LocalDateTime linkDeadline,
                          String myTeam, List<Person> teamA, List<Person> teamB,
                          String openChatUrl, LocalDateTime linkDate, String cafePlaceId, List<String> recommendedCafes,
                          String cancelReason, boolean leaderAcked,
                          boolean canLeave, boolean lateCancel, boolean reportOpen, LocalDateTime reportUntil, List<Long> myReports) {
    // U5-4: canLeave = 미팅 전이고 살아 있는 매칭, lateCancel = 지금 취소하면 경고 1회, reportOpen = 노쇼 신고 가능(확정 매칭, 미팅 시각부터 24시간)
    //       myReports = 내가 신고한 대상 회원 번호 (나만 보임, 상대는 누가 신고했는지 모름)
    // U5-3: openChatUrl·카페는 같은 매칭 사람에게만 (이 응답 자체가 참가자 전용). recommendedCafes는 대표에게만, 나머지는 빈 목록

    public record Person(MemberProfileResDto profile, String department, boolean leader, boolean me) {
    }
}
