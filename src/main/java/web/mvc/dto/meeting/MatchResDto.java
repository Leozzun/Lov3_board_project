package web.mvc.dto.meeting;

import web.mvc.dto.member.MemberProfileResDto;

import java.time.LocalDateTime;
import java.util.List;

// 매칭 결과 (같은 매칭의 2×N명만 볼 수 있음, SPEC 9-5). 오픈채팅 링크·카페는 U5-3
public record MatchResDto(Long matchId, MeetingResDto meeting, String status, Long leaderMemberNo, LocalDateTime linkDeadline,
                          String myTeam, List<Person> teamA, List<Person> teamB) {

    public record Person(MemberProfileResDto profile, String department, boolean leader, boolean me) {
    }
}
