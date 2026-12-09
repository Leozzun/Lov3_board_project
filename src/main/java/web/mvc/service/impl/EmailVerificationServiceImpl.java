package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.EmailVerification;
import web.mvc.exception.EmailVerificationException;
import web.mvc.repository.EmailVerificationRepository;
import web.mvc.service.BlockedEmailService;
import web.mvc.service.EmailSender;
import web.mvc.service.EmailVerificationService;
import web.mvc.util.HashUtil;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 가입 이메일 인증 코드
 * - 6자리 숫자, 10분 유효, 가장 최근에 보낸 코드만 유효
 * - 같은 이메일: 1분에 1번, 24시간에 5번까지
 * - 같은 IP: 1시간·24시간 횟수 제한 (이메일을 바꿔가며 보내는 남용 방지). 횟수는 application.properties의 email-verification.*
 * - 틀린 코드는 5번까지. 넘으면 코드를 다시 받아야 함
 * - 이미 가입된 이메일·학교 메일이 아닌 메일은 MemberService.sendSignupCode에서 보내기 전에 거절 (2026-12-09 변경: 가입 여부를 알려줌)
 * - 인증 성공 시 일회용 가입 토큰 발급 (DB에는 해시). 가입은 이메일 + 토큰으로만 가능하고, 인증 후 30분 안에 한 번만 사용
 *   → 남이 인증만 해두고 가입 안 한 이메일로 다른 사람이 가입하는 것을 막음
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private static final int CODE_VALID_MINUTES = 10;
    private static final int RESEND_INTERVAL_SECONDS = 60;
    private static final int EMAIL_DAILY_LIMIT = 5;
    private static final int MAX_ATTEMPTS = 5;
    private static final int EMAIL_MAX_LENGTH = 50;   // member.email 컬럼 길이
    private static final int SIGNUP_TOKEN_VALID_MINUTES = 30;

    private static final Pattern EMAIL_FORMAT = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final EmailVerificationRepository emailVerificationRepository;
    private final EmailSender emailSender;
    private final BlockedEmailService blockedEmailService;
    private final Clock clock;

    @Value("${email-verification.ip-hourly-limit}")
    private int ipHourlyLimit;

    @Value("${email-verification.ip-daily-limit}")
    private int ipDailyLimit;

    private final SecureRandom random = new SecureRandom();

    @Override
    public void sendCode(String email, String requestIp) {
        String normalized = normalize(email);
        issue(normalized, requestIp, EmailVerification.PURPOSE_SIGNUP, null, "[UNIV3] 회원가입 이메일 인증 코드", "회원가입", "가입 화면");
    }

    // 학교 인증 코드 (U2): 가입 코드와 같은 제한(같은 메일 1분·하루 5회, IP) + 회원당 하루 5회
    @Override
    public void sendSchoolCode(Long memberNo, String schoolEmail, String requestIp) {
        String normalized = normalize(schoolEmail);
        if (emailVerificationRepository.countByMemberNoAndPurposeAndRegDateAfter(memberNo, EmailVerification.PURPOSE_SCHOOL,
                LocalDateTime.now(clock).minusDays(1)) >= EMAIL_DAILY_LIMIT) {
            throw new EmailVerificationException("오늘은 학교 인증 코드를 더 받을 수 없어요. 내일 다시 시도해 주세요.", HttpStatus.TOO_MANY_REQUESTS);
        }
        issue(normalized, requestIp, EmailVerification.PURPOSE_SCHOOL, memberNo, "[UNIV3] 학교 인증 코드", "학교 인증", "마이페이지 학교 인증 화면");
    }

    // 코드 발급·저장·발송 (가입·학교 인증 공통)
    private void issue(String normalized, String requestIp, String purpose, Long memberNo, String subject, String what, String where) {
        LocalDateTime now = LocalDateTime.now(clock);

        // 1. 같은 이메일 재발송 간격 (1분)
        emailVerificationRepository.findFirstByEmailOrderByVerificationIdDesc(normalized).ifPresent(last -> {
            if (last.getRegDate().isAfter(now.minusSeconds(RESEND_INTERVAL_SECONDS))) {
                throw new EmailVerificationException("인증 코드는 1분에 한 번만 받을 수 있어요. 잠시 후 다시 시도해 주세요.",
                        HttpStatus.TOO_MANY_REQUESTS);
            }
        });

        // 2. 같은 이메일 하루 횟수
        if (emailVerificationRepository.countByEmailAndRegDateAfter(normalized, now.minusDays(1)) >= EMAIL_DAILY_LIMIT) {
            throw new EmailVerificationException("이 이메일로는 오늘 더 이상 인증 코드를 받을 수 없어요. 내일 다시 시도해 주세요.",
                    HttpStatus.TOO_MANY_REQUESTS);
        }

        // 3. 같은 IP 횟수 (진짜 사용자 IP를 알 때만. 내부망 IP면 모든 사용자가 같은 IP로 보여서 건너뜀)
        if (isPublicIp(requestIp)) {
            if (emailVerificationRepository.countByRequestIpAndRegDateAfter(requestIp, now.minusHours(1)) >= ipHourlyLimit
                    || emailVerificationRepository.countByRequestIpAndRegDateAfter(requestIp, now.minusDays(1)) >= ipDailyLimit) {
                throw new EmailVerificationException("인증 코드 요청이 너무 많아요. 잠시 후 다시 시도해 주세요.",
                        HttpStatus.TOO_MANY_REQUESTS);
            }
        } else {
            log.warn("인증 코드 발송: 사용자 IP를 확인할 수 없어 IP 제한을 건너뜀 (requestIp={})", requestIp);
        }

        // 4. 코드 생성·저장 후 발송 (발송이 실패하면 트랜잭션이 롤백되어 횟수에 포함되지 않음)
        String code = String.format("%06d", random.nextInt(1_000_000));

        EmailVerification verification = new EmailVerification();
        verification.setPurpose(purpose);
        verification.setMemberNo(memberNo);
        verification.setEmail(normalized);
        verification.setCodeHash(hash(normalized, code));
        verification.setRequestIp(requestIp);
        verification.setExpireDate(now.plusMinutes(CODE_VALID_MINUTES));
        verification.setRegDate(now);
        emailVerificationRepository.save(verification);

        try {
            emailSender.send(normalized, subject, mailText(code, what, where), mailHtml(code, what, where));
        } catch (MailException e) {
            log.error("인증 메일 발송 실패: {}", normalized, e);
            throw new EmailVerificationException("메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    // 틀린 코드면 시도 횟수를 저장한 채로 예외를 던져야 하므로, 이 예외로는 롤백하지 않음
    @Override
    @Transactional(noRollbackFor = EmailVerificationException.class)
    public String verifyCode(String email, String code) {

        String normalized = normalize(email);
        LocalDateTime now = LocalDateTime.now(clock);
        EmailVerification verification = checkCode(normalized, code, EmailVerification.PURPOSE_SIGNUP, null);

        // 가입 차단 이메일 (정지 상태로 탈퇴한 회원). 코드가 맞은 뒤에 확인해서, 메일함 주인만 알 수 있게 함
        if (blockedEmailService.isBlocked(normalized)) {
            throw new EmailVerificationException("가입할 수 없는 이메일이에요.");
        }

        // 일회용 가입 토큰 (32바이트 랜덤). 원문은 응답으로만 주고 DB에는 해시만 저장
        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String signupToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);

        verification.setVerifiedDate(now);
        verification.setSignupTokenHash(sha256(signupToken));
        return signupToken;
    }

    // 학교 인증 코드 확인 (U2). 이 회원이 받은 가장 최근 학교 인증 코드만
    @Override
    @Transactional(noRollbackFor = EmailVerificationException.class)
    public void verifySchoolCode(Long memberNo, String schoolEmail, String code) {
        EmailVerification verification = checkCode(normalize(schoolEmail), code, EmailVerification.PURPOSE_SCHOOL, memberNo);
        verification.setVerifiedDate(LocalDateTime.now(clock));
    }

    // 인증 성공 후 그 학교 메일의 코드 기록 삭제 (학교 메일 원문을 남기지 않음, SPEC 17장)
    @Override
    public void deleteSchoolCodes(String schoolEmail) {
        emailVerificationRepository.deleteByEmailAndPurpose(normalize(schoolEmail), EmailVerification.PURPOSE_SCHOOL);
    }

    // 가장 최근 코드만 확인 (예전 코드는 새 코드를 받는 순간 무효). 틀리면 시도 횟수를 올리고 예외
    private EmailVerification checkCode(String normalized, String code, String purpose, Long memberNo) {
        LocalDateTime now = LocalDateTime.now(clock);
        EmailVerification verification = emailVerificationRepository.findTopByEmailAndPurposeOrderByVerificationIdDesc(normalized, purpose)
                .filter(v -> v.getVerifiedDate() == null && v.getExpireDate().isAfter(now))
                .filter(v -> memberNo == null || memberNo.equals(v.getMemberNo()))
                .orElseThrow(() -> new EmailVerificationException("인증 코드가 만료되었거나 없어요. 코드를 다시 받아 주세요."));

        if (verification.getAttemptCount() >= MAX_ATTEMPTS) {
            throw new EmailVerificationException("입력 횟수를 넘었어요. 코드를 다시 받아 주세요.");
        }

        if (code == null || !MessageDigest.isEqual(
                hash(normalized, code.trim()).getBytes(StandardCharsets.UTF_8),
                verification.getCodeHash().getBytes(StandardCharsets.UTF_8))) {
            verification.setAttemptCount(verification.getAttemptCount() + 1);
            int left = MAX_ATTEMPTS - verification.getAttemptCount();
            throw new EmailVerificationException(left > 0
                    ? "인증 코드가 올바르지 않아요. (남은 횟수 " + left + "번)"
                    : "입력 횟수를 넘었어요. 코드를 다시 받아 주세요.");
        }
        return verification;
    }

    @Override
    public String consumeSignupToken(String email, String signupToken) {

        String normalized = normalize(email);
        LocalDateTime now = LocalDateTime.now(clock);

        if (signupToken == null || signupToken.isBlank()) {
            throw new EmailVerificationException("이메일 인증을 먼저 완료해 주세요.");
        }

        // 다른 이메일의 토큰이어도 같은 메시지 (어떤 이메일의 토큰인지 알려주지 않음)
        EmailVerification verification = emailVerificationRepository.findBySignupTokenHash(sha256(signupToken))
                .filter(v -> v.getEmail().equals(normalized))
                .orElseThrow(() -> new EmailVerificationException("이메일 인증 정보가 올바르지 않아요. 다시 인증해 주세요."));

        if (verification.getTokenUsedDate() != null) {
            throw new EmailVerificationException("이미 가입에 사용한 인증이에요. 다시 인증해 주세요.");
        }
        if (!verification.getVerifiedDate().plusMinutes(SIGNUP_TOKEN_VALID_MINUTES).isAfter(now)) {
            throw new EmailVerificationException("이메일 인증 후 30분이 지났어요. 다시 인증해 주세요.");
        }

        verification.setTokenUsedDate(now);
        return normalized;
    }

    // 메일 본문 (외부 링크·이미지 없이: 스팸 분류 방지). what: "회원가입"/"학교 인증", where: 코드를 넣을 화면
    private String mailText(String code, String what, String where) {
        return "UNIV3 " + what + " 인증 코드\n\n"
                + "인증 코드: " + code + "\n"
                + where + "에 이 코드를 " + CODE_VALID_MINUTES + "분 안에 입력해 주세요.\n\n"
                + "UNIV3에서 " + what + "을 요청하지 않았다면 이 메일을 무시해 주세요. 아무 일도 일어나지 않습니다.\n"
                + "- UNIV3";
    }

    private String mailHtml(String code, String what, String where) {
        return "<div style=\"font-family:sans-serif;max-width:480px;margin:0 auto;padding:24px;color:#0a0a0a\">"
                + "<p style=\"font-size:14px;font-weight:800;letter-spacing:4px;margin:0 0 24px\">UNIV3</p>"
                + "<p style=\"font-size:16px;margin:0 0 16px\">" + what + " 인증 코드입니다.</p>"
                + "<p style=\"font-size:32px;font-weight:700;letter-spacing:8px;margin:0 0 16px\">" + code + "</p>"
                + "<p style=\"font-size:14px;color:#5a5a5a;margin:0 0 24px\">" + where + "에 이 코드를 "
                + CODE_VALID_MINUTES + "분 안에 입력해 주세요.</p>"
                + "<p style=\"font-size:12px;color:#a0a0a0;margin:0\">UNIV3에서 " + what + "을 요청하지 않았다면 이 메일을 무시해 주세요. "
                + "아무 일도 일어나지 않습니다.</p>"
                + "</div>";
    }

    // 이메일 형식 확인 + 앞뒤 공백 제거, 소문자로 통일
    private String normalize(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > EMAIL_MAX_LENGTH || !EMAIL_FORMAT.matcher(normalized).matches()) {
            throw new EmailVerificationException("이메일 형식이 올바르지 않아요.");
        }
        return normalized;
    }

    // 코드 원문 대신 저장하는 값. 6자리라 해시만으로 완전히 숨길 수는 없지만, 10분 만료·5회 제한과 함께 원문 노출을 막음
    private String hash(String email, String code) {
        return sha256(email + ":" + code);
    }

    private String sha256(String value) {
        return HashUtil.sha256(value);
    }

    // 사설·루프백·링크로컬 IP가 아니면 true (IP 문자열은 DNS 조회 없이 해석됨)
    private boolean isPublicIp(String ip) {
        try {
            InetAddress address = InetAddress.getByName(ip);
            boolean uniqueLocalV6 = address.getAddress().length == 16 && (address.getAddress()[0] & 0xFE) == 0xFC;
            return !(address.isSiteLocalAddress() || address.isLoopbackAddress()
                    || address.isLinkLocalAddress() || address.isAnyLocalAddress() || uniqueLocalV6);
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
