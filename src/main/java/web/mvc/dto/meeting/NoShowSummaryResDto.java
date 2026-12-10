package web.mvc.dto.meeting;

import java.time.LocalDateTime;

// 관리자: 노쇼 신고가 들어온 매칭 (숫자만, U5-4). 누가 신고했는지·누구인지는 열어 볼 때만(열람 기록)
public record NoShowSummaryResDto(Long matchId, Long meetingId, String kind, int teamSize, LocalDateTime meetAt,
                                  long reports, long reporters, long targets, boolean confirmed, LocalDateTime lastReportDate) {
}
