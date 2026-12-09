package web.mvc.service;

import web.mvc.dto.meeting.MeetingResDto;

import java.util.List;

// 사용자 미팅 (U5-1: 모집 중 목록. 신청·매칭은 U5-2)
public interface MeetingService {

    List<MeetingResDto> getOpenMeetings(Long memberNo, String kind);
}
