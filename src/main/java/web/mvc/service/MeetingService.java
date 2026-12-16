package web.mvc.service;

import web.mvc.dto.meeting.ApplyResDto;
import web.mvc.dto.meeting.BlockResDto;
import web.mvc.dto.meeting.MatchResDto;
import web.mvc.dto.meeting.MeetingListResDto;
import web.mvc.dto.meeting.MeetingStatsResDto;
import web.mvc.dto.meeting.MyMeetingResDto;

import java.util.List;

// 사용자 미팅 (U5-1 목록, U5-2 신청·매칭·인원·내 신청·매칭 결과·차단)
public interface MeetingService {

    MeetingListResDto getOpenMeetings(Long memberNo, String kind);

    // 관리자가 고른 학교의 모집 중 모임 (2026-12-16): 보기만, 공강 표시·신청 제한 없음. 학교 확인은 부르는 쪽에서
    MeetingListResDto getOpenMeetingsBySchool(Long schoolId, String kind);

    ApplyResDto apply(Long memberNo, Long meetingId);

    void cancel(Long memberNo, Long applicationId);

    MeetingStatsResDto getStats(Long memberNo, Long meetingId);

    List<MyMeetingResDto> getMine(Long memberNo);

    MatchResDto getMatch(Long memberNo, Long matchId);

    void block(Long memberNo, Long targetNo);

    void unblock(Long memberNo, Long targetNo);

    List<BlockResDto> getBlocks(Long memberNo);
}
