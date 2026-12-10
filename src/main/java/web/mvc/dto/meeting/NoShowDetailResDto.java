package web.mvc.dto.meeting;

import java.time.LocalDateTime;
import java.util.List;

// 관리자: 노쇼 신고가 들어온 매칭 하나 열어 보기 (U5-4, 열 때마다 meeting_match_access_log). 오픈채팅 링크·카페 등 미팅 내용은 넣지 않음
public record NoShowDetailResDto(Long matchId, Long meetingId, String kind, int teamSize, LocalDateTime meetAt, String status,
                                 List<Person> members, List<Report> reports, List<MeetingWarningAdminResDto> warnings) {

    public record Person(Long memberNo, String memberId, String name, String team, boolean leader) {
    }

    public record Report(Long reporterMemberNo, Long targetMemberNo, LocalDateTime regDate) {
    }
}
