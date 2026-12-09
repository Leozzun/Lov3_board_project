package web.mvc.service;

import web.mvc.dto.meeting.MeetingAdminResDto;
import web.mvc.dto.meeting.MeetingReqDto;

import java.util.List;

// 관리자 미팅 모임 (U5-1): 매주 과팅 초안 자동 생성 → 수정·승인, 학팅 등록
public interface MeetingAdminService {

    // status = null이면 지난주부터 전부
    List<MeetingAdminResDto> getMeetings(String status);

    MeetingAdminResDto create(Long adminNo, MeetingReqDto dto);

    MeetingAdminResDto update(Long meetingId, MeetingReqDto dto);

    MeetingAdminResDto open(Long meetingId);

    MeetingAdminResDto cancel(Long meetingId);

    // 미팅을 켠 학교마다 다음 주 과팅 초안(2:2·3:3·4:4). 이미 있으면 건너뜀 → 만든 개수
    int createWeeklyDrafts();

    // 모집 마감·끝·승인 안 된 초안 취소 (조건부 UPDATE) → 바뀐 개수 [마감, 끝, 취소]
    int[] updateStatuses();
}
