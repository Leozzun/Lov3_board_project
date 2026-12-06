package web.mvc.service;

public interface EmailVerificationService {

    // 인증 코드 발송. 이미 가입된 이메일인지는 알려주지 않음(가입 완료 단계에서만 검사)
    void sendCode(String email, String requestIp);

    // 인증 코드 확인. 맞으면 인증 완료 처리
    void verifyCode(String email, String code);
}
