package web.mvc.dto.home;

// 홈 프로필 줄 (U6): 본인에게만. 닉네임·학과·학교·학교 인증 여부·대표 사진 서명 URL(1시간)만 — 이메일·생년월일·아이디·상태는 넣지 않음
public record HomeProfileResDto(String name, String department, String schoolName, boolean schoolVerified, String photoUrl) {
}
