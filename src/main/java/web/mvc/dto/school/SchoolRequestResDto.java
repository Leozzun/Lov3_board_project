package web.mvc.dto.school;

import java.time.LocalDateTime;

// 관리자 "추가 요청" 목록 한 줄: 도메인, 요청한 회원 수, 최근 요청 시각 (처리 전 요청만)
public record SchoolRequestResDto(String domain, long requestCount, LocalDateTime lastRequestDate) {
}
