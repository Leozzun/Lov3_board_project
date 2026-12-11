package web.mvc.dto.meeting;

import java.time.LocalDateTime;
import java.util.List;

// 사용자 미팅 목록 + 서버 현재 시각 (마감 카운트다운을 휴대폰 시계가 아니라 서버 시각 기준으로 맞추려고)
// restriction (U5-4): 내 경고·신청 제한. 제한 중이면 신청 화면에 "○월 ○일까지 신청할 수 없어요" + 경고 내역
public record MeetingListResDto(LocalDateTime now, List<OpenMeetingResDto> meetings, MeetingRestrictionResDto restriction) {
}
