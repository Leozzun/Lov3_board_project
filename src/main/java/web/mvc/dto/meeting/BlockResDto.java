package web.mvc.dto.meeting;

import java.time.LocalDateTime;

// 내 차단 목록 한 줄
public record BlockResDto(Long memberNo, String name, LocalDateTime regDate) {
}
