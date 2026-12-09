package web.mvc.dto.meeting;

import java.time.LocalDateTime;
import java.util.List;

// 사용자 미팅 목록 + 서버 현재 시각 (마감 카운트다운을 휴대폰 시계가 아니라 서버 시각 기준으로 맞추려고)
public record MeetingListResDto(LocalDateTime now, List<MeetingResDto> meetings) {
}
