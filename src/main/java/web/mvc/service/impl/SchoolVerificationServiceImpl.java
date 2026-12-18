package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.crypto.EmailHasher;
import web.mvc.domain.Member;
import web.mvc.domain.School;
import web.mvc.domain.SchoolDomain;
import web.mvc.dto.school.MySchoolResDto;
import web.mvc.exception.MemberException;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.SchoolDomainRepository;
import web.mvc.repository.SchoolDomainRequestRepository;
import web.mvc.domain.SchoolDomainRequest;
import web.mvc.service.BlockedEmailService;
import web.mvc.service.EmailVerificationService;
import web.mvc.service.SchoolVerificationService;
import web.mvc.service.TimetableCatalogService;
import web.mvc.util.SchoolDomainMatcher;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 학교 인증 (UNIV3 U2, SPEC 2장)
 * - 학교 메일 도메인으로 학교 판별 → 코드 메일(가입 인증 코드와 같은 표·같은 제한) → 성공하면 학교·인증 시각·학교 메일 해시 저장
 * - 학교 메일은 원문 대신 EmailHasher(HMAC) 해시만 회원에 저장, 인증 성공 후 코드 기록도 삭제
 * - 같은 학교 메일은 한 계정만, 정지 상태로 탈퇴한 회원의 학교 메일은 차단 목록
 * - 다른 학교로 바꾸기는 30일에 한 번 (같은 학교의 다른 메일로 다시 인증하는 건 제한 없음, 메일 해시만 바뀜)
 * - 학교를 바꿀 때 진행 중인 과팅이 있으면 막기 (U5에서 추가), 이전 학교 게시판 글은 남김 (U3)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class SchoolVerificationServiceImpl implements SchoolVerificationService {

    static final int CHANGE_INTERVAL_DAYS = 30;
    private static final int EMAIL_MAX_LENGTH = 50;
    private static final Pattern EMAIL_FORMAT = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern DOMAIN_FORMAT = Pattern.compile("^(?=.{4,100}$)([a-z0-9]([a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,}$");
    static final int REQUEST_DAILY_LIMIT = 5;
    // 학교 메일이 아닌 게 분명한 메일 서비스 (추가 요청 받지 않음)
    private static final Set<String> PUBLIC_MAIL_DOMAINS = Set.of(
            "gmail.com", "naver.com", "daum.net", "hanmail.net", "kakao.com", "nate.com", "outlook.com", "hotmail.com",
            "live.com", "icloud.com", "me.com", "yahoo.com", "yahoo.co.kr", "proton.me", "protonmail.com");

    private final MemberRepository memberRepository;
    private final SchoolDomainRepository schoolDomainRepository;
    private final SchoolDomainRequestRepository schoolDomainRequestRepository;
    private final EmailVerificationService emailVerificationService;
    private final BlockedEmailService blockedEmailService;
    private final EmailHasher emailHasher;
    private final TimetableCatalogService timetableCatalogService;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public MySchoolResDto getMySchool(Long memberNo) {
        return toResDto(member(memberNo));
    }

    @Override
    public String sendCode(Long memberNo, String schoolEmail, String requestIp) {
        Member member = member(memberNo);
        String email = normalize(schoolEmail);
        School school = checkAllowed(member, email);
        emailVerificationService.sendSchoolCode(memberNo, email, requestIp);
        return school.getSchoolName();
    }

    // READ COMMITTED: 학교를 바꾸면 회원 행을 잠근 뒤 시간표를 읽어 과목 목록 표시를 다시 계산 (SPEC 7-6)
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MySchoolResDto verify(Long memberNo, String schoolEmail, String code) {
        Member member = member(memberNo);
        String email = normalize(schoolEmail);
        School school = checkAllowed(member, email);          // 코드를 받은 뒤 상태가 바뀌었을 수 있어서 다시 확인
        emailVerificationService.verifySchoolCode(memberNo, email, code);
        apply(member, school, email);
        emailVerificationService.deleteSchoolCodes(email);
        return toResDto(member);
    }

    @Override
    public String requestSchool(Long memberNo, String schoolEmail) {
        String domain = SchoolDomainMatcher.domainOf(normalize(schoolEmail));
        if (PUBLIC_MAIL_DOMAINS.contains(domain) || !DOMAIN_FORMAT.matcher(domain).matches()) {
            throw new MemberException("학교 메일 주소로 요청해 주세요.");
        }
        if (SchoolDomainMatcher.match(domain, schoolDomainRepository.findAllOfActiveSchools()).isPresent()) {
            throw new MemberException("이미 인증할 수 있는 학교예요. 인증 코드를 받아 주세요.");
        }
        String done = "추가 요청을 받았어요. 학교 메일 주소를 확인한 뒤 추가할게요.";
        // 같은 회원·같은 도메인은 1번만 셈. 가입 전 요청은 처리 전인 같은 도메인이 있으면 1번만
        boolean exists = memberNo == null
                ? schoolDomainRequestRepository.existsByDomainAndMemberNoIsNullAndStatus(domain, SchoolDomainRequest.STATUS_PENDING)
                : schoolDomainRequestRepository.existsByDomainAndMemberNo(domain, memberNo);
        if (exists) {
            return done;
        }
        if (memberNo != null && schoolDomainRequestRepository.countByMemberNoAndRegDateAfter(memberNo, LocalDateTime.now(clock).minusDays(1)) >= REQUEST_DAILY_LIMIT) {
            throw new MemberException("오늘은 추가 요청을 더 할 수 없어요. 내일 다시 시도해 주세요.", HttpStatus.TOO_MANY_REQUESTS);
        }
        SchoolDomainRequest request = new SchoolDomainRequest();
        request.setDomain(domain);
        request.setMemberNo(memberNo);
        request.setRegDate(LocalDateTime.now(clock));
        try {
            schoolDomainRequestRepository.saveAndFlush(request);
        } catch (DataIntegrityViolationException e) {                    // 동시에 두 번 누른 경우
            return done;
        }
        return done;
    }

    @Override
    @Transactional(readOnly = true)
    public String requireSignupSchoolEmail(String email) {
        String normalized = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > EMAIL_MAX_LENGTH || !EMAIL_FORMAT.matcher(normalized).matches()) {
            throw new MemberException("이메일 형식이 올바르지 않아요.");
        }
        if (findSchool(SchoolDomainMatcher.domainOf(normalized)) == null) {
            throw new MemberException("등록된 학교 메일로만 가입할 수 있어요.", HttpStatus.UNPROCESSABLE_ENTITY);   // 422: 화면이 "우리 학교 추가 요청" 버튼
        }
        if (memberRepository.existsBySchoolEmailHash(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, normalized))) {
            throw new MemberException("이미 다른 계정에서 인증한 학교 메일이에요.", HttpStatus.CONFLICT);
        }
        return normalized;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MySchoolResDto verifyWithSignupEmail(Long memberNo) {
        Member member = member(memberNo);
        if (member.getEmail() == null || signupEmailDomain(member) == null) {
            throw new MemberException("가입 이메일이 학교 메일이 아니에요. 학교 메일로 코드를 받아 인증해 주세요.");
        }
        String email = normalize(member.getEmail());
        School school = checkAllowed(member, email);
        apply(member, school, email);
        return toResDto(member);
    }

    @Override
    @Transactional(readOnly = true)
    public void requireSchoolVerified(Member member) {
        if ("ROLE_ADMIN".equals(member.getRole())) {
            return;
        }
        if (!member.isSchoolVerified()) {
            throw new MemberException("학교 인증을 하면 쓸 수 있어요. 프로필에서 학교 메일로 인증해 주세요.", HttpStatus.FORBIDDEN);
        }
    }

    @Override
    public void verifyOnSignup(Member member) {
        String email = member.getEmail() == null ? "" : member.getEmail().strip().toLowerCase(Locale.ROOT);
        School school = findSchool(SchoolDomainMatcher.domainOf(email));
        if (school == null) {
            throw new MemberException("등록된 학교 메일로만 가입할 수 있어요.", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        String hash = emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email);
        // 차단된 학교 메일이거나 다른 계정이 이미 인증한 메일이면 가입 자체를 막음 (예외 → 가입 트랜잭션 롤백)
        if (blockedEmailService.isSchoolEmailBlocked(hash)) {
            throw new MemberException("가입할 수 없는 학교 메일이에요.");
        }
        if (memberRepository.existsBySchoolEmailHashAndMemberNoNot(hash, member.getMemberNo())) {
            throw new MemberException("이미 다른 계정에서 인증한 학교 메일이에요.", HttpStatus.CONFLICT);
        }
        member.setSchool(school);
        member.setSchoolVerifiedDate(LocalDateTime.now(clock));
        member.setSchoolEmailHash(hash);
        try {
            memberRepository.flush();
        } catch (DataIntegrityViolationException e) {      // 동시에 같은 메일로 인증한 경우 (유니크 제약)
            throw new MemberException("이미 다른 계정에서 인증한 학교 메일이에요.", HttpStatus.CONFLICT);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public String lookupSchoolName(String domain) {
        String d = domain == null ? "" : domain.strip().toLowerCase(Locale.ROOT);
        if (d.startsWith("@")) d = d.substring(1);
        if (!DOMAIN_FORMAT.matcher(d).matches()) return null;
        School school = findSchool(d);
        return school == null ? null : school.getSchoolName();
    }

    // 메일 도메인 → 사용 중인 학교 (없으면 null)
    private School findSchool(String domain) {
        return SchoolDomainMatcher.match(domain, schoolDomainRepository.findAllOfActiveSchools()).map(SchoolDomain::getSchool).orElse(null);
    }

    // 학교 판별 + 차단·중복·30일 제한 확인
    private School checkAllowed(Member member, String email) {
        String domain = SchoolDomainMatcher.domainOf(email);
        School school = findSchool(domain);
        if (school == null) {
            throw new MemberException("아직 지원하지 않는 학교예요 (" + domain + "). 학교 메일이 맞는지 확인해 주세요.",
                    HttpStatus.UNPROCESSABLE_ENTITY);      // 422: 화면이 "추가 요청하기" 버튼을 보여줌
        }
        String hash = emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email);
        if (blockedEmailService.isSchoolEmailBlocked(hash)) {
            throw new MemberException("인증할 수 없는 학교 메일이에요.");
        }
        if (memberRepository.existsBySchoolEmailHashAndMemberNoNot(hash, member.getMemberNo())) {
            throw new MemberException("이미 다른 계정에서 인증한 학교 메일이에요.", HttpStatus.CONFLICT);
        }
        LocalDate next = nextChangeDate(member);
        if (member.isSchoolVerified() && !member.getSchool().getSchoolId().equals(school.getSchoolId()) && next != null) {
            throw new MemberException("학교는 " + CHANGE_INTERVAL_DAYS + "일에 한 번 바꿀 수 있어요. " + next + "부터 바꿀 수 있어요.");
        }
        return school;
    }

    // 같은 학교면 메일 해시만, 다른 학교(또는 처음)면 학교·인증 시각까지
    private void apply(Member member, School school, String email) {
        boolean sameSchool = member.isSchoolVerified() && member.getSchool().getSchoolId().equals(school.getSchoolId());
        member.setSchoolEmailHash(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email));
        if (!sameSchool) {
            member.setSchool(school);
            member.setSchoolVerifiedDate(LocalDateTime.now(clock));
            member.setDepartmentId(null);       // 학과 목록은 학교마다 따로 (이름은 그대로, 직접 입력으로 남음, U4-7)
        }
        try {
            memberRepository.flush();
        } catch (DataIntegrityViolationException e) {      // 동시에 같은 메일로 인증한 경우 (유니크 제약)
            throw new MemberException("이미 다른 계정에서 인증한 학교 메일이에요.", HttpStatus.CONFLICT);
        }
        // 과목 목록은 학교마다 따로라 이전 학교에서 빼고 새 학교로 다시 표시 (SPEC 7-6)
        if (!sameSchool) timetableCatalogService.onSchoolChanged(member.getMemberNo());
    }

    private LocalDate nextChangeDate(Member member) {
        if (!member.isSchoolVerified() || member.getSchoolVerifiedDate() == null) return null;
        LocalDate next = member.getSchoolVerifiedDate().toLocalDate().plusDays(CHANGE_INTERVAL_DAYS);
        return next.isAfter(LocalDate.now(clock)) ? next : null;
    }

    // 가입 이메일의 학교 도메인 (학교 메일이 아니면 null)
    private SchoolDomain signupEmailDomain(Member member) {
        return SchoolDomainMatcher.match(SchoolDomainMatcher.domainOf(member.getEmail()), schoolDomainRepository.findAllOfActiveSchools()).orElse(null);
    }

    private MySchoolResDto toResDto(Member member) {
        // 가입 이메일이 학교 메일이고, 아직 그 메일로 인증하지 않았을 때만 "이 메일로 학교 인증" 버튼
        SchoolDomain signup = member.getEmail() == null ? null : signupEmailDomain(member);
        boolean signupAlreadyUsed = signup != null && emailHasher.hash(EmailHasher.SCHOOL_EMAIL, member.getEmail()).equals(member.getSchoolEmailHash());
        School offer = signup == null || signupAlreadyUsed ? null : signup.getSchool();
        School school = member.getSchool();
        return new MySchoolResDto(
                school == null ? null : school.getSchoolId(),
                school == null ? null : school.getSchoolName(),
                school == null ? null : member.getSchoolVerifiedDate(),
                nextChangeDate(member),
                offer == null ? null : offer.getSchoolId(),
                offer == null ? null : offer.getSchoolName());
    }

    private String normalize(String email) {
        String e = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (e.length() > EMAIL_MAX_LENGTH || !EMAIL_FORMAT.matcher(e).matches()) {
            throw new MemberException("학교 메일 형식이 올바르지 않아요.");
        }
        return e;
    }

    private Member member(Long memberNo) {
        return memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));
    }
}
