package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 가입 이메일 인증 코드 (발송 1건 = 1행)
// 같은 이메일로 여러 번 받으면 가장 최근 코드만 유효
@Entity
@Table(name = "email_verification")
@Getter @Setter @NoArgsConstructor
public class EmailVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "verification_id")
    private Long verificationId;

    @Column(name = "email", nullable = false, length = 50)
    private String email;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;               // SHA-256(email:code), 코드 원문은 저장하지 않음

    @Column(name = "request_ip", nullable = false, length = 45)
    private String requestIp;              // 발송을 요청한 IP (IP별 발송 제한용)

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;          // 틀린 코드 입력 횟수

    @Column(name = "expire_date", nullable = false)
    private LocalDateTime expireDate;

    @Column(name = "verified_date")
    private LocalDateTime verifiedDate;    // 인증 성공 시각 (null이면 미인증)

    @Column(name = "signup_token_hash", length = 64, unique = true)
    private String signupTokenHash;        // 인증 성공 시 발급한 일회용 가입 토큰의 해시 (원문은 응답으로만 전달)

    @Column(name = "token_used_date")
    private LocalDateTime tokenUsedDate;   // 가입에 사용한 시각 (null이면 아직 안 씀)

    // purpose 값: 가입(SIGNUP) / 학교 인증(SCHOOL, U2)
    public static final String PURPOSE_SIGNUP = "SIGNUP";
    public static final String PURPOSE_SCHOOL = "SCHOOL";

    @Column(name = "purpose", nullable = false, length = 20)
    private String purpose = PURPOSE_SIGNUP;

    @Column(name = "member_no")
    private Long memberNo;                 // 학교 인증을 요청한 회원 (가입 코드는 null)

    // 발송 제한 계산에 쓰므로 서비스에서 Clock 기준으로 직접 넣음 (@CreationTimestamp 대신)
    @Column(name = "reg_date", nullable = false, updatable = false)
    private LocalDateTime regDate;
}
