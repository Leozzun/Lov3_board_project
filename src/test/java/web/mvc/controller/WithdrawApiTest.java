package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Board;
import web.mvc.domain.EmailVerification;
import web.mvc.domain.Member;
import web.mvc.domain.MemberAgreement;
import web.mvc.repository.BlockedEmailRepository;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.EmailVerificationRepository;
import web.mvc.repository.MemberAgreementRepository;
import web.mvc.repository.MemberPhotoRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.service.EmailSender;
import web.mvc.service.S3FileService;
import web.mvc.support.TestMembers;
import web.mvc.crypto.EmailHasher;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 3-4: 탈퇴 익명화 (로컬 MySQL, 메일·S3는 Mock)
 */
@SpringBootTest
@AutoConfigureMockMvc
class WithdrawApiTest {

    private static final Pattern CODE = Pattern.compile("(\\d{6})");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private MemberRepository memberRepository;
    @Autowired private MemberAgreementRepository memberAgreementRepository;
    @Autowired private EmailVerificationRepository emailVerificationRepository;
    @Autowired private BlockedEmailRepository blockedEmailRepository;
    @Autowired private BoardRepository boardRepository;
    @Autowired private MemberPhotoRepository memberPhotoRepository;

    @Autowired private EmailHasher emailHasher;
    @Autowired private JdbcTemplate jdbcTemplate;

    @MockBean private EmailSender emailSender;
    @MockBean private S3FileService s3FileService;

    private final List<Long> boards = new ArrayList<>();
    private final List<String> blockedEmails = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        boards.forEach(id -> boardRepository.findById(id).ifPresent(boardRepository::delete));
        for (String email : blockedEmails) {
            blockedEmailRepository.findAll().stream()
                    .filter(b -> b.getEmailHash().equals(blockedHash(email)))
                    .forEach(blockedEmailRepository::delete);
        }
        emailVerificationRepository.deleteAll(emailVerificationRepository.findAll().stream()
                .filter(v -> v.getEmail().endsWith(TestMembers.EMAIL_DOMAIN)).toList());
        testMembers.cleanUp();
        boards.clear();
        blockedEmails.clear();
    }

    // 가입 차단 이메일 해시 (EmailHasher HMAC, blocked-email 용도)
    private String blockedHash(String email) {
        return emailHasher.hash(EmailHasher.BLOCKED_EMAIL, email);
    }

    private String random(int length) {
        return UUID.randomUUID().toString().replace("-", "").substring(0, length);
    }

    private Member member(String role) {
        return testMembers.create(role, LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                               String bearer, Object body) throws Exception {
        if (bearer != null) builder.header("Authorization", bearer);
        return mockMvc.perform(builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions withdraw(Member member, String pwd) throws Exception {
        return json(post("/members/my/withdraw"), testMembers.bearer(member), Map.of("pwd", pwd));
    }

    private Board board(Member writer) {
        Board board = new Board();
        board.setTitle("제목-" + random(6));
        board.setContent("내용");
        board.setMember(writer);
        board = boardRepository.save(board);
        boards.add(board.getBoardId());
        return board;
    }

    private void photo(Member member, String key, int order) {
        web.mvc.domain.MemberPhoto photo = new web.mvc.domain.MemberPhoto();
        photo.setMember(member);
        photo.setImageKey(key);
        photo.setSortOrder(order);
        photo.setRegDate(LocalDateTime.now());
        memberPhotoRepository.save(photo);
    }

    private void verification(String email) {
        EmailVerification v = new EmailVerification();
        v.setEmail(email);
        v.setCodeHash("x".repeat(64));
        v.setRequestIp("203.0.113.1");
        v.setExpireDate(LocalDateTime.now().plusMinutes(10));
        v.setRegDate(LocalDateTime.now());
        emailVerificationRepository.save(v);
    }

    // 이메일 인증 → 가입 토큰 (같은 이메일 재가입 확인용)
    private ResultActions verifyEmail(String email) throws Exception {
        json(post("/members/email-verifications"), null, Map.of("email", email)).andExpect(status().isOk());
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).send(anyString(), anyString(), text.capture(), anyString());
        Matcher m = CODE.matcher(text.getValue());
        assertThat(m.find()).isTrue();
        return json(post("/members/email-verifications/verify"), null, Map.of("email", email, "code", m.group(1)));
    }

    private ResultActions signUp(String id, String email, String token) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("id", id);
        body.put("pwd", "abcd1234");
        body.put("email", email);
        body.put("signupToken", token);
        body.put("agreeAge14", true);
        body.put("agreeTermsOfService", true);
        body.put("agreePrivacyCollection", true);
        body.put("agreeOverseasTransfer", true);
        return json(post("/members"), null, body);
    }

    private String token(ResultActions verified) throws Exception {
        return objectMapper.readTree(verified.andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .get("signupToken").asText();
    }

    private void trackSignedUp(String id) {
        memberRepository.findById(id).ifPresent(m -> testMembers.track(m.getMemberNo()));
    }

    // ---------- 본인 탈퇴 ----------

    @Test
    void 탈퇴하면_개인정보_게시글_인증기록을_지우고_약관기록은_남긴다() throws Exception {
        Member me = member("ROLE_USER");
        Member other = member("ROLE_USER");
        me.setIntroduce("소개");
        memberRepository.save(me);
        photo(me, "profile/11111111-2222-3333-4444-555555555555.jpg", 0);
        photo(me, "profile/22222222-2222-3333-4444-555555555555.jpg", 1);
        MemberAgreement agreement = new MemberAgreement();
        agreement.setMember(me);
        agreement.setAgreementType(MemberAgreement.TERMS_OF_SERVICE);
        agreement.setAgreementVersion("v1");
        agreement.setAgreeDate(LocalDateTime.now());
        memberAgreementRepository.save(agreement);
        verification(me.getEmail());

        Board myBoard = board(me);
        Board otherBoard = board(other);

        withdraw(me, "abcd1234").andExpect(status().isNoContent());

        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getId()).isEqualTo("withdrawn_" + me.getMemberNo());
        assertThat(saved.getName()).isEqualTo("withdrawn_" + me.getMemberNo());
        assertThat(saved.getEmail()).isNull();
        assertThat(saved.getIntroduce()).isNull();
        assertThat(saved.getGender()).isNull();
        assertThat(saved.getBirthDate()).isNull();
        assertThat(saved.getStatus()).isEqualTo(Member.STATUS_WITHDRAWN);
        assertThat(saved.getWithdrawDate()).isNotNull();
        assertThat(passwordEncoder.matches("abcd1234", saved.getPwd())).isFalse();

        assertThat(memberAgreementRepository.findByMember_MemberNo(me.getMemberNo())).hasSize(1);
        assertThat(emailVerificationRepository.findFirstByEmailOrderByVerificationIdDesc(me.getEmail())).isEmpty();
        assertThat(boardRepository.findById(myBoard.getBoardId())).isEmpty();       // 내 글 삭제
        assertThat(boardRepository.findById(otherBoard.getBoardId())).isPresent();  // 남의 글은 그대로

        // 사진(전부)은 커밋 후 S3에서 삭제, 사진 목록도 비움
        verify(s3FileService).deleteAfterCommit("profile/11111111-2222-3333-4444-555555555555.jpg");
        verify(s3FileService).deleteAfterCommit("profile/22222222-2222-3333-4444-555555555555.jpg");
        assertThat(memberPhotoRepository.findAll()).noneMatch(p -> p.getMember().getMemberNo().equals(me.getMemberNo()));
        // 일반 탈퇴는 가입 차단 대상 아님
        assertThat(blockedEmailRepository.existsByEmailHash(blockedHash(me.getEmail()))).isFalse();
    }

    // U8: 차단(한 것·당한 것)·하루 사용 횟수는 탈퇴할 때 바로 삭제, 다른 회원 것은 그대로. 남의 글에서 받은 익명 번호는 남김(번호 재사용 방지)
    @Test
    void 탈퇴하면_차단_사용횟수를_바로_지우고_익명번호는_남긴다() throws Exception {
        Member me = member("ROLE_USER");
        Member other = member("ROLE_USER");
        Member third = member("ROLE_USER");
        Board otherBoard = board(other);
        jdbcTemplate.update("INSERT INTO board_anonymous (board_id, member_no, anonymous_no) VALUES (?, ?, 1), (?, ?, 2)",
                otherBoard.getBoardId(), me.getMemberNo(), otherBoard.getBoardId(), third.getMemberNo());
        jdbcTemplate.update("INSERT INTO member_block (member_no, blocked_member_no, reg_date) VALUES (?, ?, NOW(6)), (?, ?, NOW(6)), (?, ?, NOW(6))",
                me.getMemberNo(), other.getMemberNo(), other.getMemberNo(), me.getMemberNo(), other.getMemberNo(), third.getMemberNo());
        jdbcTemplate.update("INSERT INTO member_daily_usage (usage_date, member_no, feature, call_count) VALUES (CURDATE(), ?, 'TEST', 1), (CURDATE(), ?, 'TEST', 1)",
                me.getMemberNo(), other.getMemberNo());

        withdraw(me, "abcd1234").andExpect(status().isNoContent());

        assertThat(count("SELECT COUNT(*) FROM board_anonymous WHERE member_no = ?", me.getMemberNo())).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM board_anonymous WHERE member_no = ?", third.getMemberNo())).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM member_block WHERE member_no = ? OR blocked_member_no = ?", me.getMemberNo(), me.getMemberNo())).isZero();
        assertThat(count("SELECT COUNT(*) FROM member_block WHERE member_no = ? AND blocked_member_no = ?", other.getMemberNo(), third.getMemberNo())).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM member_daily_usage WHERE member_no = ?", me.getMemberNo())).isZero();
        assertThat(count("SELECT COUNT(*) FROM member_daily_usage WHERE member_no = ?", other.getMemberNo())).isEqualTo(1);
        assertThat(boardRepository.findById(otherBoard.getBoardId())).isPresent();
    }

    private long count(String sql, Object... args) {
        return jdbcTemplate.queryForObject(sql, Long.class, args);
    }

    @Test
    void 비밀번호가_틀리면_탈퇴되지_않는다() throws Exception {
        Member me = member("ROLE_USER");

        withdraw(me, "wrong1234")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("비밀번호가 올바르지 않아요."));

        assertThat(memberRepository.findById(me.getMemberNo()).orElseThrow().getStatus()).isEqualTo(Member.STATUS_ACTIVE);
    }

    @Test
    void 탈퇴_직후_기존_토큰은_401이고_예전_아이디로_로그인할_수_없다() throws Exception {
        Member me = member("ROLE_USER");
        String bearer = testMembers.bearer(me);

        withdraw(me, "abcd1234").andExpect(status().isNoContent());

        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("탈퇴한 계정이에요."));
        mockMvc.perform(post("/login").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", me.getId()).param("password", "abcd1234"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 올바르지 않습니다."));
    }

    @Test
    void legacy_사진은_다른_곳에서_같은_키를_쓰면_지우지_않는다() throws Exception {
        String shared = "legacy/shared-" + random(6) + ".jpg";
        Member me = member("ROLE_USER");
        Member other = member("ROLE_USER");
        photo(me, shared, 0);
        photo(other, shared, 0);

        withdraw(me, "abcd1234").andExpect(status().isNoContent());
        verify(s3FileService, never()).deleteAfterCommit(shared);

        // 마지막 사용자가 탈퇴하면 삭제
        withdraw(other, "abcd1234").andExpect(status().isNoContent());
        verify(s3FileService).deleteAfterCommit(shared);
    }

    // ---------- 재가입 ----------

    @Test
    void 일반_탈퇴_후_같은_아이디와_이메일로_다시_가입할_수_있다() throws Exception {
        Member me = member("ROLE_USER");
        String id = me.getId();
        String email = me.getEmail();
        withdraw(me, "abcd1234").andExpect(status().isNoContent());

        String token = token(verifyEmail(email));
        signUp(id, email, token).andExpect(status().isCreated());
        trackSignedUp(id);
    }

    @Test
    void 정지_회원을_강제_탈퇴하면_같은_이메일로_다시_가입할_수_없다() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        Member suspended = member("ROLE_USER");
        String email = suspended.getEmail();
        blockedEmails.add(email);
        json(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/admin/members/" + suspended.getMemberNo()),
                admin, Map.of("birthDate", LocalDate.now().minusYears(13).toString()))
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(delete("/admin/members/" + suspended.getMemberNo()).header("Authorization", admin))
                .andExpect(status().isNoContent());

        assertThat(blockedEmailRepository.findAll()).anySatisfy(b -> {
            assertThat(b.getEmailHash()).isEqualTo(blockedHash(email));
            assertThat(b.getBlockReason()).isEqualTo(Member.REASON_UNDER_AGE);
        });

        // 인증 코드 확인 단계에서 거부 (대소문자·공백이 달라도 같은 이메일)
        verifyEmail("  " + email.toUpperCase() + " ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("가입할 수 없는 이메일이에요."));
    }

    @Test
    void 인증을_먼저_받아둔_뒤_차단된_이메일도_가입_단계에서_거부() throws Exception {
        String email = "it-" + random(8) + TestMembers.EMAIL_DOMAIN;
        String token = token(verifyEmail(email));

        blockedEmails.add(email);
        blockedEmailRepository.save(blocked(email));

        signUp("it" + random(8), email, token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("가입할 수 없는 이메일이에요."));
    }

    private web.mvc.domain.BlockedEmail blocked(String email) {
        web.mvc.domain.BlockedEmail b = new web.mvc.domain.BlockedEmail();
        b.setEmailHash(blockedHash(email));
        b.setBlockReason(Member.REASON_UNDER_AGE);
        b.setRegDate(LocalDateTime.now());
        return b;
    }

    // ---------- 관리자 강제 탈퇴 ----------

    @Test
    void 관리자_강제_탈퇴도_익명화하고_본인과_이미_탈퇴한_회원은_거부() throws Exception {
        Member adminMember = member("ROLE_ADMIN");
        String admin = testMembers.bearer(adminMember);
        Member target = member("ROLE_USER");

        mockMvc.perform(delete("/admin/members/" + target.getMemberNo()).header("Authorization", admin))
                .andExpect(status().isNoContent());
        Member saved = memberRepository.findById(target.getMemberNo()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(Member.STATUS_WITHDRAWN);
        assertThat(saved.getEmail()).isNull();

        mockMvc.perform(delete("/admin/members/" + target.getMemberNo()).header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이미 탈퇴한 회원이에요."));
        mockMvc.perform(delete("/admin/members/" + adminMember.getMemberNo()).header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("본인 계정은 강제 탈퇴할 수 없어요."));
    }

    // ---------- 탈퇴한 사람의 글 ----------

    @Test
    void 탈퇴하면_그_회원의_글이_목록과_상세에서_사라진다() throws Exception {
        Member writer = member("ROLE_USER");
        Board board = board(writer);
        String viewer = testMembers.bearer("ROLE_USER");    // 게시판은 로그인 필요 (UNIV3)
        mockMvc.perform(get("/boards/" + board.getBoardId()).header("Authorization", viewer)).andExpect(status().isOk());

        withdraw(writer, "abcd1234").andExpect(status().isNoContent());

        mockMvc.perform(get("/boards/" + board.getBoardId()).header("Authorization", viewer)).andExpect(status().isNotFound());
        mockMvc.perform(get("/boards").param("size", "100").header("Authorization", viewer)).andExpect(jsonPath("$.content[?(@.boardId == " + board.getBoardId() + ")]").isEmpty());
    }

    // ---------- 생년월일 미입력 회원 ----------

    @Test
    void 닉네임을_정하지_않은_회원도_탈퇴할_수_있다() throws Exception {
        Member me = testMembers.create("ROLE_USER", null, passwordEncoder.encode("abcd1234"));
        me.setName(null);                                         // 가입 직후 (온보딩 전)
        memberRepository.save(me);
        String bearer = testMembers.bearer(me);

        // 다른 쓰기 요청은 닉네임 먼저
        json(put("/members/my"), bearer, Map.of("introduce", "안녕"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("닉네임을 먼저 정해 주세요."));

        json(post("/members/my/withdraw"), bearer, Map.of("pwd", "abcd1234")).andExpect(status().isNoContent());

        assertThat(memberRepository.findById(me.getMemberNo()).orElseThrow().getStatus()).isEqualTo(Member.STATUS_WITHDRAWN);
    }

    @Test
    void 학교_인증_전_계정도_탈퇴할_수_있다() throws Exception {
        Member me = testMembers.createUnverified("ROLE_USER", null, passwordEncoder.encode("abcd1234"));
        String bearer = testMembers.bearer(me);

        mockMvc.perform(get("/boards").header("Authorization", bearer)).andExpect(status().isForbidden());
        json(post("/members/my/withdraw"), bearer, Map.of("pwd", "abcd1234")).andExpect(status().isNoContent());
        assertThat(memberRepository.findById(me.getMemberNo()).orElseThrow().getStatus()).isEqualTo(Member.STATUS_WITHDRAWN);
    }

    // ---------- 예약 접두어 ----------

    @Test
    void withdrawn_으로_시작하는_아이디와_닉네임은_쓸_수_없다() throws Exception {
        mockMvc.perform(get("/members/check").param("id", "Withdrawn_123")).andExpect(jsonPath("$").value(false));

        String email = "it-" + random(8) + TestMembers.EMAIL_DOMAIN;
        signUp("withdrawn_" + random(4), email, token(verifyEmail(email)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("사용할 수 없는 아이디예요."));

        Member me = member("ROLE_USER");
        // 닉네임은 최대 10자라 접두어 자체(10자, 대소문자 무시)만 해당
        json(put("/members/my"), testMembers.bearer(me), Map.of("name", "Withdrawn_"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("사용할 수 없는 닉네임이에요."));
    }
}
