package web.mvc.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.EmailVerification;

import java.time.LocalDateTime;
import java.util.Optional;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    // 이 이메일로 가장 최근에 보낸 코드 (재발송 간격 확인)
    Optional<EmailVerification> findFirstByEmailOrderByVerificationIdDesc(String email);

    // 용도(가입/학교 인증)별 가장 최근 코드를 잠그고 조회 (코드 확인 시 시도 횟수를 동시에 올리지 못하게)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailVerification> findTopByEmailAndPurposeOrderByVerificationIdDesc(String email, String purpose);

    // 기간 안에 이 회원이 받은 학교 인증 코드 수 (회원당 하루 제한)
    long countByMemberNoAndPurposeAndRegDateAfter(Long memberNo, String purpose, LocalDateTime after);

    // 학교 인증 성공 후 그 학교 메일의 코드 기록 삭제
    @Modifying
    @Query("DELETE FROM EmailVerification v WHERE v.email = :email AND v.purpose = :purpose")
    void deleteByEmailAndPurpose(@Param("email") String email, @Param("purpose") String purpose);

    // 탈퇴 시 그 회원이 받은 학교 인증 코드 기록 삭제
    @Modifying
    @Query("DELETE FROM EmailVerification v WHERE v.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);

    // 가입 토큰으로 조회, 잠금 (같은 토큰으로 동시에 두 번 가입하지 못하게)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailVerification> findBySignupTokenHash(String signupTokenHash);

    // 기간 안에 이 이메일로 보낸 횟수
    long countByEmailAndRegDateAfter(String email, LocalDateTime after);

    // 기간 안에 이 IP에서 요청한 발송 횟수
    long countByRequestIpAndRegDateAfter(String requestIp, LocalDateTime after);

    // 탈퇴 시 그 이메일의 인증 기록 삭제 (이메일이 들어 있으므로)
    @Modifying
    @Query("DELETE FROM EmailVerification v WHERE v.email = :email")
    void deleteByEmail(@Param("email") String email);

    // 보관 기간 (U8): 만든 지 24시간 지난 인증 기록 (코드 10분·가입 토큰 30분이라 이미 못 씀, 발송 제한은 최근 24시간만 셈)
    @Modifying
    @Query("DELETE FROM EmailVerification v WHERE v.regDate < :cutoff")
    int deleteCreatedBefore(@Param("cutoff") LocalDateTime cutoff);
}
