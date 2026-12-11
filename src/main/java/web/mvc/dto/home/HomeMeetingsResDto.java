package web.mvc.dto.home;

import web.mvc.dto.meeting.OpenMeetingResDto;
import web.mvc.dto.meeting.MeetingRestrictionResDto;

import java.util.List;

// 홈 모집 중 과팅·학팅 (U6): 종류마다 최대 2개 + 전체 개수("더 보기"). restriction은 신청 제한 중일 때만 (아니면 null)
public record HomeMeetingsResDto(List<OpenMeetingResDto> dept, int deptTotal, List<OpenMeetingResDto> school, int schoolTotal,
                                 MeetingRestrictionResDto restriction) {
}
