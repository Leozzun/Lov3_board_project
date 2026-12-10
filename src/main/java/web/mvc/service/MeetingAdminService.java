package web.mvc.service;

import web.mvc.dto.meeting.MeetingAdminResDto;
import web.mvc.dto.meeting.MeetingAdminStatsResDto;
import web.mvc.dto.meeting.MeetingReqDto;

import java.util.List;

// 관리자 미팅 모임 (U5-1): 매주 과팅 초안 자동 생성 → 수정·승인, 학팅 등록
public interface MeetingAdminService {

    // status = null이면 지난주부터 전부
    // hidden = true면 숨긴 모임만 (status 무시), 아니면 숨긴 모임을 뺀 목록
    List<MeetingAdminResDto> getMeetings(String status, boolean hidden);

    MeetingAdminResDto create(Long adminNo, MeetingReqDto dto);

    MeetingAdminResDto update(Long meetingId, MeetingReqDto dto);

    MeetingAdminResDto open(Long meetingId);

    MeetingAdminResDto cancel(Long meetingId);

    // 취소 모임 삭제 (매칭이 한 번도 없었던 것만, U5-3 보완)
    void delete(Long meetingId);

    // 목록에서 숨기기·다시 보이기 (취소 모임만, V40). 매칭이 있었던 취소 모임은 지우지 않고 숨김
    MeetingAdminResDto setHidden(Long meetingId, boolean hidden);

    // 추천 카페 다시 찾기 (U5-3) → 받은 개수
    int refreshCafes(Long meetingId);

    List<String> getCafes(Long meetingId);

    // 학교 위치 고르기: 이름으로 Google 검색 (한도 초과·실패면 빈 값)
    java.util.Optional<List<web.mvc.dto.meeting.CafeHitResDto>> searchSchoolPlaces(String query);

    // 미팅을 켠 학교마다 다음 주 과팅 초안(2:2·3:3·4:4). 이미 있으면 건너뜀 → 만든 개수
    int createWeeklyDrafts();

    // 모집 마감·끝·승인 안 된 초안 취소·짝 없는 신청 만료 (조건부 UPDATE) → 바뀐 개수 [마감, 끝, 취소, 신청 만료]
    int[] updateStatuses();

    // 숫자만 (운영 관리자도). 개인 신청자 목록은 없음
    MeetingAdminStatsResDto getStats(Long meetingId);
}
