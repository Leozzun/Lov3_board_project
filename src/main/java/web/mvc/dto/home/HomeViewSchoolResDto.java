package web.mvc.dto.home;

// 관리자 홈에서 고른 학교 (2026-12-16): 화면 제목·드롭다운 표시용. 고르지 않았거나 없는·사용 안 하는 학교면 응답에 null
public record HomeViewSchoolResDto(Long schoolId, String schoolName) {
}
