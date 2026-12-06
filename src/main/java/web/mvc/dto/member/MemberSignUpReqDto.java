package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

// 회원가입 요청 DTO (최소 항목)
// 이메일은 인증을 마친 이메일 + 인증 성공 때 받은 signupToken을 함께 보내야 함
// 성별·활동 지역은 가입 후 온보딩에서 받음 (PUT /members/my/gender, /members/my/regions)
@Getter @Setter @NoArgsConstructor
public class MemberSignUpReqDto {

    private String id;
    private String pwd;                     // 8~64자, 영문·숫자 포함
    private String name;                    // 닉네임 2~10자, 중복 불가
    private String email;
    private String signupToken;             // 이메일 인증 성공 응답의 signupToken
    private LocalDate birthDate;            // yyyy-MM-dd, 만 19세 이상 (미성년자는 계정 생성 전에 거름)

    // 필수 약관 동의
    private Boolean agreeTermsOfService;    // 서비스 이용약관
    private Boolean agreePrivacyCollection; // 개인정보 수집·이용
    private Boolean agreeOverseasTransfer;  // 개인정보 국외 이전
}
