package web.mvc.dto.meeting;

import lombok.Getter;
import web.mvc.domain.Meeting;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 관리자 미팅 모임 목록·상세
@Getter
public class MeetingAdminResDto {

    private final Long meetingId;
    private final String kind;
    private final int teamSize;
    private final LocalDateTime meetAt;
    private final LocalDateTime endAt;
    private final LocalDateTime applyStart;
    private final LocalDateTime applyEnd;
    private final LocalDate weekStart;
    private final int genderCap;
    private final String intro;
    private final String status;
    private final boolean auto;                 // 자동 생성 초안이었는지
    private final List<SchoolRef> schools;

    public MeetingAdminResDto(Meeting m) {
        this.meetingId = m.getMeetingId();
        this.kind = m.getKind();
        this.teamSize = m.getTeamSize();
        this.meetAt = m.getMeetAt();
        this.endAt = m.getEndAt();
        this.applyStart = m.getApplyStart();
        this.applyEnd = m.getApplyEnd();
        this.weekStart = m.getWeekStart();
        this.genderCap = m.getGenderCap();
        this.intro = m.getIntro();
        this.status = m.getStatus();
        this.auto = m.getAutoKey() != null;
        this.schools = m.getSchools().stream().map(s -> new SchoolRef(s.getSchoolId(), s.getSchoolName())).toList();
    }

    public record SchoolRef(Long schoolId, String schoolName) {
    }
}
