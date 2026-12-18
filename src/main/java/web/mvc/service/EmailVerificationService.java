package web.mvc.service;

public interface EmailVerificationService {

    // 인증 코드 유효 시간 (분). 저장하는 만료 시각·메일 본문·발송 응답 문구·화면 타이머(expiresInSeconds)가 모두 이 값을 씀
    int CODE_VALID_MINUTES = 10;

    // 발송 응답: 안내 문구와 남은 초. 화면은 폰 시계 대신 받은 순간부터 이 초를 셈 (폰 시계가 틀려도 맞게)
    static java.util.Map<String, Object> sentResponse(String message) {
        return java.util.Map.of("message", message + " " + CODE_VALID_MINUTES + "분 안에 입력해 주세요.",
                "expiresInSeconds", CODE_VALID_MINUTES * 60);
    }

    // 인증 코드 발송. 이미 가입된 이메일인지는 알려주지 않음(가입 완료 단계에서만 검사)
    void sendCode(String email, String requestIp);

    // 인증 코드 확인. 맞으면 인증 완료 처리 후 일회용 가입 토큰을 반환 (DB에는 해시만 저장)
    String verifyCode(String email, String code);

    // 가입 시 토큰 확인·사용 처리. 이 이메일의 토큰인지, 인증 후 30분 안인지, 아직 안 썼는지 확인
    // 정규화한 이메일(소문자, 공백 제거)을 반환 → 가입에 이 값을 사용
    String consumeSignupToken(String email, String signupToken);

    // 학교 인증 (U2): 코드 발송 / 확인 / 성공 후 코드 기록 삭제
    void sendSchoolCode(Long memberNo, String schoolEmail, String requestIp);

    void verifySchoolCode(Long memberNo, String schoolEmail, String code);

    void deleteSchoolCodes(String schoolEmail);
}
