package web.mvc.support;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import web.mvc.domain.Member;
import web.mvc.jwt.JWTUtil;
import web.mvc.repository.MemberAgreementRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.SchoolRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 테스트용 실제 회원 만들기
 * JWTFilter가 요청마다 DB에서 회원을 확인하므로, 토큰의 회원이 DB에 있어야 함
 * 만든 회원은 각 테스트의 @AfterEach에서 cleanUp()으로 지움
 */
@Component
@RequiredArgsConstructor
public class TestMembers {

    public static final String EMAIL_DOMAIN = "@g.shingu.ac.kr";

    private final MemberRepository memberRepository;
    private final MemberAgreementRepository memberAgreementRepository;
    private final JWTUtil jwtUtil;
    private final SchoolRepository schoolRepository;

    private final List<Long> created = new ArrayList<>();

    private static String random(int length) {
        return UUID.randomUUID().toString().replace("-", "").substring(0, length);
    }

    public static final String DEFAULT_SCHOOL = "신구대학교";

    // 생년월일이 있는 일반 상태(ACTIVE) 회원. 일반 회원은 학교 인증까지 (학교 메일로만 가입, 2026-12-09)
    public Member create(String role) {
        return create(role, LocalDate.of(2000, 1, 1), "x");
    }

    public Member create(String role, LocalDate birthDate, String encodedPwd) {
        Member member = createUnverified(role, birthDate, encodedPwd);
        return "ROLE_USER".equals(role) ? verifySchool(member, DEFAULT_SCHOOL) : member;
    }

    // 학교 인증 전 회원 (학교 메일로만 가입하기 전에 만든 계정)
    public Member createUnverified() {
        return createUnverified("ROLE_USER", LocalDate.of(2000, 1, 1), "x");
    }

    public Member createUnverified(String role, LocalDate birthDate, String encodedPwd) {
        Member member = new Member();
        member.setId("it" + random(8));
        member.setPwd(encodedPwd);
        member.setName("t" + random(6));
        member.setEmail("it-" + random(8) + EMAIL_DOMAIN);
        member.setGender("MALE");
        member.setBirthDate(birthDate);
        member.setRole(role);
        Member saved = memberRepository.save(member);
        created.add(saved.getMemberNo());
        return saved;
    }

    public String bearer(Member member) {
        return bearer(member, 60_000L);
    }

    public String bearer(Member member, long expiredMs) {
        return "Bearer " + jwtUtil.createJwt(member, member.getRole(), expiredMs);
    }

    // 회원을 만들고 바로 그 회원의 토큰
    public String bearer(String role) {
        return bearer(create(role));
    }

    // 학교 인증한 회원으로 만들기 (U2: 글쓰기 등 학교 인증이 필요한 기능 테스트). 학교 메일 해시는 임의 값
    public Member verifySchool(Member member, String schoolName) {
        member.setSchool(schoolRepository.findBySchoolName(schoolName).orElseThrow());
        member.setSchoolVerifiedDate(LocalDateTime.now());
        member.setSchoolEmailHash(UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", ""));
        return memberRepository.save(member);
    }

    // 다른 곳(가입 API 등)에서 만든 회원도 같이 지우도록 등록
    public void track(Long memberNo) {
        created.add(memberNo);
    }

    public void cleanUp() {
        for (Long memberNo : created) {
            memberAgreementRepository.deleteAll(memberAgreementRepository.findByMember_MemberNo(memberNo));
        }
        memberRepository.deleteAllById(created);
        created.clear();
    }
}
