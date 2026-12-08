package web.mvc.service;

public interface BlockedEmailService {

    // 가입이 차단된 이메일인지 (이메일은 정규화 전후 상관없음)
    boolean isBlocked(String email);

    // 가입 차단 (이미 있으면 그대로)
    void block(String email, String reason);

    // 학교 메일 차단 여부 / 차단 (해시는 EmailHasher.SCHOOL_EMAIL 용도, 회원에 저장된 값과 같음)
    boolean isSchoolEmailBlocked(String schoolEmailHash);

    void blockSchoolEmail(String schoolEmailHash, String reason);
}
