package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


// 회원가입 요청 DTO (최소 항목, 2026-12-09: 약관 → 아이디·비밀번호 → 학교 메일 인증 화면 단계를 한 번에 보냄)
// 이메일은 인증을 마친 학교 메일 + 인증 성공 때 받은 signupToken을 함께 보내야 함
// 닉네임·성별은 가입 후 온보딩(PUT /members/my/name, /gender), 생년월일은 과팅·학팅 첫 참여 때(U5)
@Getter @Setter @NoArgsConstructor
public class MemberSignUpReqDto {

    private String id;                      // 영문 소문자·숫자·밑줄 4~20자
    private String pwd;                     // 8~64자, 영문·숫자 포함
    private String email;
    private String signupToken;             // 이메일 인증 성공 응답의 signupToken

    // 필수 약관 동의 + 만 14세 이상 본인 확인
    private Boolean agreeAge14;             // "만 14세 이상입니다"
    private Boolean agreeTermsOfService;    // 서비스 이용약관
    private Boolean agreePrivacyCollection; // 개인정보 수집·이용
    private Boolean agreeOverseasTransfer;  // 개인정보 국외 이전
}
