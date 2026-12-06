package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 가입 차단 이메일 (이용 정지 상태에서 탈퇴한 회원의 이메일 해시)
// 이메일 원문은 저장하지 않음. 개인정보처리방침에 "부정 가입 방지 목적 보관" 고지 필요(16단계)
@Entity
@Table(name = "blocked_email")
@Getter @Setter @NoArgsConstructor
public class BlockedEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "blocked_email_id")
    private Long blockedEmailId;

    @Column(name = "email_hash", nullable = false, unique = true, length = 64)
    private String emailHash;              // SHA-256(소문자·공백 제거한 이메일)

    @Column(name = "block_reason", nullable = false, length = 50)
    private String blockReason;            // 탈퇴 당시 정지 이유 (UNDER_AGE, ADMIN 등)

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
