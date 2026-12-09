package web.mvc.dto.report;

// 익명 작성자 확인 결과 (관리자만)
public record AnonymousRevealResDto(Long writerNo, String writerName, String writerStatus, String schoolName) {
}
