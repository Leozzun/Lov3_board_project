package web.mvc.dto.meeting;

import lombok.Getter;
import web.mvc.domain.Meeting;

/**
 * 모집 중 목록 항목 (U6-a): 모임 정보 + 그 시각에 내 수업이 있는지
 * classAtMeeting: true 수업 있음 / false 공강 / null 그 학기 시간표 없음(또는 관리자)
 * 값 하나만 내보내고 과목·시간대는 넣지 않음. 내 미팅·매칭 응답은 MeetingResDto 그대로(이 필드 없음)
 */
@Getter
public class OpenMeetingResDto extends MeetingResDto {

    private final Boolean classAtMeeting;

    public OpenMeetingResDto(Meeting m, Boolean classAtMeeting) {
        super(m);
        this.classAtMeeting = classAtMeeting;
    }
}
