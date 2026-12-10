package web.mvc.dto.meeting;

import java.time.LocalDateTime;

// 관리자 매칭 열람 기록 (U5-4): 누가·언제·어떤 매칭
public record MatchAccessLogResDto(Long logId, Long adminMemberNo, Long matchId, LocalDateTime regDate) {
}
