package web.mvc.dto.meeting;

import lombok.Getter;
import web.mvc.domain.Meeting;
import web.mvc.domain.School;

import java.time.LocalDateTime;
import java.util.List;

// 사용자 미팅 모임 목록 (모집 중만). 신청 인원은 U5-2 (GET /meetings/{id}/stats)
@Getter
public class MeetingResDto {

    private final Long meetingId;
    private final String kind;
    private final int teamSize;
    private final LocalDateTime meetAt;
    private final LocalDateTime applyEnd;
    private final String intro;
    private final List<String> schoolNames;

    public MeetingResDto(Meeting m) {
        this.meetingId = m.getMeetingId();
        this.kind = m.getKind();
        this.teamSize = m.getTeamSize();
        this.meetAt = m.getMeetAt();
        this.applyEnd = m.getApplyEnd();
        this.intro = m.getIntro();
        this.schoolNames = m.getSchools().stream().map(School::getSchoolName).toList();
    }
}
