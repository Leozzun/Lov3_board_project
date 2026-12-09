package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Member;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.SchoolRepository;
import web.mvc.service.BoardService;
import web.mvc.support.TestMembers;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U3-1: 게시판 종류·학교, 같은 학교만, 익명, 삭제 30일 보관, 연락처 커뮤니티 모드
@SpringBootTest
@AutoConfigureMockMvc
class BoardApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MemberRepository memberRepository;
    @Autowired private SchoolRepository schoolRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private BoardService boardService;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM board WHERE title LIKE 'u3-%'");
        testMembers.cleanUp();
    }

    private Member student(String school) {
        return testMembers.verifySchool(testMembers.create("ROLE_USER"), school);
    }

    private ResultActions write(Member member, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/boards").header("Authorization", testMembers.bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private Map<String, Object> body(String title, String scope, String type, Boolean anonymous) {
        Map<String, Object> b = new HashMap<>();
        b.put("title", title);
        b.put("content", "내용");
        if (scope != null) b.put("scope", scope);
        if (type != null) b.put("boardType", type);
        if (anonymous != null) b.put("anonymous", anonymous);
        return b;
    }

    private long id(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("boardId").asLong();
    }

    @Test
    void 우리_학교_게시판은_같은_학교_회원만_목록과_상세() throws Exception {
        Member shingu = student("신구대학교");
        Member snu = student("서울대학교");
        long boardId = id(write(shingu, body("u3-학교글", "SCHOOL", "INFO", null)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.scope").value("SCHOOL"))
                .andExpect(jsonPath("$.schoolName").value("신구대학교"))
                .andExpect(jsonPath("$.boardType").value("INFO")));

        mockMvc.perform(get("/boards").param("scope", "SCHOOL").param("boardType", "INFO").header("Authorization", testMembers.bearer(student("신구대학교"))))
                .andExpect(jsonPath("$.content[*].title", hasItem("u3-학교글")));
        mockMvc.perform(get("/boards").param("scope", "SCHOOL").param("boardType", "INFO").header("Authorization", testMembers.bearer(snu)))
                .andExpect(jsonPath("$.content[*].title", not(hasItem("u3-학교글"))));
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(snu))).andExpect(status().isForbidden());
        // 전체 게시판 목록에는 안 나옴
        mockMvc.perform(get("/boards").header("Authorization", testMembers.bearer(shingu)))
                .andExpect(jsonPath("$.content[*].title", not(hasItem("u3-학교글"))));
        // 학교 인증 전 계정(학교 메일로만 가입하기 전): 게시판 전부 403
        String unverified = testMembers.bearer(testMembers.createUnverified());
        mockMvc.perform(get("/boards").param("scope", "SCHOOL").header("Authorization", unverified)).andExpect(status().isForbidden());
        mockMvc.perform(get("/boards").header("Authorization", unverified)).andExpect(status().isForbidden());
        // 관리자는 schoolId로
        Long shinguId = schoolRepository.findBySchoolName("신구대학교").orElseThrow().getSchoolId();
        String admin = testMembers.bearer("ROLE_ADMIN");
        mockMvc.perform(get("/boards").param("scope", "SCHOOL").param("boardType", "INFO").param("schoolId", shinguId.toString()).header("Authorization", admin))
                .andExpect(jsonPath("$.content[*].title", hasItem("u3-학교글")));
        mockMvc.perform(get("/boards").param("scope", "SCHOOL").header("Authorization", admin)).andExpect(status().isBadRequest());
    }

    @Test
    void 관리자는_학교_인증_없이_고른_학교_게시판에_쓰고_숨긴_글과_댓글도_본다() throws Exception {
        Member admin = testMembers.create("ROLE_ADMIN");
        long shinguId = schoolRepository.findBySchoolName("신구대학교").orElseThrow().getSchoolId();
        Map<String, Object> b = body("u3-관리자글", "SCHOOL", "INFO", null);
        b.put("schoolId", shinguId);
        long boardId = id(write(admin, b).andExpect(status().isCreated()).andExpect(jsonPath("$.schoolName").value("신구대학교")));
        mockMvc.perform(put("/boards/" + boardId).header("Authorization", testMembers.bearer(admin)).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body("u3-관리자글-수정", null, null, null)))).andExpect(status().isOk());
        // 그 학교 회원에게 보임
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(student("신구대학교")))).andExpect(status().isOk());

        // 신고로 숨긴 글·댓글: 회원에게는 안 보이고 관리자에게는 hidden 표시와 함께 보임
        long hiddenId = id(write(student("신구대학교"), body("u3-숨김글", "SCHOOL", "FREE", null)).andExpect(status().isCreated()));
        mockMvc.perform(post("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(student("신구대학교")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"숨길 댓글\"}")).andExpect(status().isCreated());
        jdbcTemplate.update("UPDATE board SET status = 'HIDDEN' WHERE board_id = ?", hiddenId);
        jdbcTemplate.update("UPDATE board_comment SET status = 'HIDDEN' WHERE board_id = ?", boardId);
        String adminBearer = testMembers.bearer(admin);
        mockMvc.perform(get("/boards").param("scope", "SCHOOL").param("schoolId", String.valueOf(shinguId)).header("Authorization", adminBearer))
                .andExpect(jsonPath("$.content[?(@.boardId == " + hiddenId + ")].hidden", hasItem(true)));
        mockMvc.perform(get("/boards").param("scope", "SCHOOL").header("Authorization", testMembers.bearer(student("신구대학교"))))
                .andExpect(jsonPath("$.content[*].title", not(hasItem("u3-숨김글"))));
        mockMvc.perform(get("/boards/" + boardId + "/comments").header("Authorization", adminBearer))
                .andExpect(jsonPath("$[0].hidden").value(true)).andExpect(jsonPath("$[0].content").value("숨길 댓글"));
        mockMvc.perform(get("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(student("신구대학교"))))
                .andExpect(jsonPath("$.length()").value(0));
        jdbcTemplate.update("DELETE FROM board_comment WHERE board_id = ?", boardId);
    }

    @Test
    void 게시판_종류_규칙과_익명() throws Exception {
        Member me = student("신구대학교");
        write(me, body("u3-x", "ALL", "INFO", null)).andExpect(status().isBadRequest());          // 전체는 자유만
        write(me, body("u3-x", "SCHOOL", "NOTICE", null)).andExpect(status().isBadRequest());
        write(testMembers.create("ROLE_ADMIN"), body("u3-x", "SCHOOL", "FREE", null)).andExpect(status().isBadRequest());  // 관리자는 학교를 골라야 함

        // 비밀은 항상 익명, 작성자 정보 없음, 본인에게만 mine=true
        long secret = id(write(me, body("u3-비밀", "SCHOOL", "SECRET", false)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.anonymous").value(true))
                .andExpect(jsonPath("$.member").doesNotExist())
                .andExpect(jsonPath("$.mine").value(true)));
        mockMvc.perform(get("/boards/" + secret).header("Authorization", testMembers.bearer(student("신구대학교"))))
                .andExpect(jsonPath("$.member").doesNotExist())
                .andExpect(jsonPath("$.mine").value(false));
        // 자유 게시판 익명 선택
        write(me, body("u3-익명자유", "ALL", "FREE", true)).andExpect(jsonPath("$.anonymous").value(true)).andExpect(jsonPath("$.member").doesNotExist());
        // 실명 글은 작성자 + 학교 이름
        write(me, body("u3-실명", null, null, null)).andExpect(jsonPath("$.scope").value("ALL"))
                .andExpect(jsonPath("$.member.schoolName").value("신구대학교"))
                .andExpect(jsonPath("$.member.verified").value(true));
    }

    @Test
    void 연락처는_막고_일반_링크는_허용() throws Exception {
        Member me = student("신구대학교");
        Map<String, Object> b = body("u3-링크", "ALL", "FREE", null);
        b.put("content", "기사 https://news.naver.com/article/1 참고");
        write(me, b).andExpect(status().isCreated());
        b.put("content", "오픈채팅 https://open.kakao.com/o/abc");
        write(me, b).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("연락처로 보이는 부분이 있어요: 'https://open.kakao.com/o/abc'"));
        b.put("content", " ");
        write(me, b).andExpect(status().isBadRequest());
        b.put("content", "가".repeat(2001));
        write(me, b).andExpect(status().isBadRequest());
    }

    @Test
    void 삭제는_화면에서_사라지고_30일_뒤_완전_삭제() throws Exception {
        Member me = student("신구대학교");
        long boardId = id(write(me, body("u3-삭제", null, null, null)));
        mockMvc.perform(delete("/boards/" + boardId).header("Authorization", testMembers.bearer(student("신구대학교")))).andExpect(status().isBadRequest());
        mockMvc.perform(delete("/boards/" + boardId).header("Authorization", testMembers.bearer(me))).andExpect(status().isNoContent());
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(me))).andExpect(status().isNotFound());
        mockMvc.perform(get("/boards/my").header("Authorization", testMembers.bearer(me))).andExpect(jsonPath("$.length()").value(0));
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM board WHERE board_id = ?", String.class, boardId)).isEqualTo("DELETED");

        boardService.purgeDeleted();     // 아직 30일 안 됨
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM board WHERE board_id = ?", Integer.class, boardId)).isEqualTo(1);
        jdbcTemplate.update("UPDATE board SET delete_date = DATE_SUB(NOW(), INTERVAL 31 DAY) WHERE board_id = ?", boardId);
        boardService.purgeDeleted();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM board WHERE board_id = ?", Integer.class, boardId)).isZero();
    }

    @Test
    void 학교를_바꾸면_이전_학교_글은_보기_삭제만() throws Exception {
        Member me = student("신구대학교");
        long boardId = id(write(me, body("u3-이전학교", "SCHOOL", "FREE", null)));
        testMembers.verifySchool(memberRepository.findById(me.getMemberNo()).orElseThrow(), "서울대학교");

        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(me))).andExpect(status().isOk());   // 작성자 본인은 봄
        mockMvc.perform(put("/boards/" + boardId).header("Authorization", testMembers.bearer(me)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"u3-수정\",\"content\":\"c\"}")).andExpect(status().isForbidden());
        mockMvc.perform(get("/boards/my").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$[0].schoolName").value("신구대학교"));
        // 이전 학교 회원은 계속 봄, 새 학교 게시판에는 안 나옴
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(student("신구대학교")))).andExpect(status().isOk());
        mockMvc.perform(get("/boards").param("scope", "SCHOOL").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.content[*].title", not(hasItem("u3-이전학교"))));
        mockMvc.perform(delete("/boards/" + boardId).header("Authorization", testMembers.bearer(me))).andExpect(status().isNoContent());
    }
}
