package web.mvc.service;

import web.mvc.dto.meeting.CafeHitResDto;
import web.mvc.dto.meeting.CafePhotoResDto;
import web.mvc.dto.meeting.CafeResDto;
import web.mvc.dto.meeting.LeaveResDto;

import java.util.List;
import java.util.Optional;

// 매칭 뒤: 대표 안내 확인, 오픈채팅 링크, 카페, 링크 마감 처리 (U5-3, SPEC 9-5·9-7)
public interface MeetingMatchService {

    void ackLeader(Long memberNo, Long matchId);

    void postOpenChat(Long memberNo, Long matchId, String url);

    void chooseCafe(Long memberNo, Long matchId, String placeId);

    // 대표만. 한도 초과·실패면 빈 값
    Optional<List<CafeHitResDto>> searchCafes(Long memberNo, Long matchId, String query);

    CafeResDto cafeInfo(Long memberNo, Long matchId, String placeId);

    Optional<CafePhotoResDto> cafePhoto(Long memberNo, Long matchId, String placeId);

    // 링크 마감이 지난 매칭 번호 (상태 작업)
    List<Long> findLinkExpired();

    // 마감 처리 한 건: 매칭 취소, 대표 신청 취소 + 경고 1회, 나머지는 풀로(이틀 전 전) 또는 신청 취소. 이미 처리됐으면 false
    boolean expireLink(Long matchId);

    // 참가자가 매칭 후 취소 (U5-4). 24시간 안이면 경고 1회 → warned
    LeaveResDto leave(Long memberNo, Long matchId);

    // 노쇼 신고 (U5-4). 같은 대상 두 번은 한 번으로, 서로 다른 2명이면 대상 경고 2회
    void reportNoShow(Long reporterNo, Long matchId, Long targetNo);
}
