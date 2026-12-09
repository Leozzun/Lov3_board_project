package web.mvc.dto.report;

import java.time.LocalDateTime;

// 익명 작성자 확인 기록 한 줄: 누가·언제·어떤 글·사유
public record AnonymousRevealLogResDto(Long logId, Long adminNo, String adminName, String targetType, Long targetId,
                                       Long writerNo, String reason, LocalDateTime regDate) {
}
