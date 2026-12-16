package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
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
import web.mvc.service.BoardCommentService;
import web.mvc.support.TestMembers;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U3-2: 댓글·답글(1단계), 익명 번호, 삭제된 댓글 자리, 30일 정리, 탈퇴
@SpringBootTest
@AutoConfigureMockMvc
class BoardCommentApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private BoardCommentService boardCommentService;
    @Autowired private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM board WHERE title LIKE 'u3c-%'");     // 댓글·익명 번호는 CASCADE
        testMembers.cleanUp();
    }

    private Member student(String school) {
        return testMembers.verifySchool(testMembers.create("ROLE_USER"), school);
    }

    private long board(Member writer, String scope, String type) throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("title", "u3c-글");
        b.put("content", "내용");
        b.put("scope", scope);
        b.put("boardType", type);
        return objectMapper.readTree(mockMvc.perform(post("/boards").header("Authorization", testMembers.bearer(writer))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(b)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("boardId").asLong();
    }

    private ResultActions comment(Member member, long boardId, String content, Boolean anonymous, Long parentId) throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("content", content);
        if (anonymous != null) b.put("anonymous", anonymous);
        if (parentId != null) b.put("parentCommentId", parentId);
        return mockMvc.perform(post("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(b)));
    }

    private long id(ResultActions r) throws Exception {
        return objectMapper.readTree(r.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("commentId").asLong();
    }

    private JsonNode list(Member viewer, long boardId) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(viewer)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    void 답글은_1단계_답글에_답하면_원_댓글_아래로_댓글_수() throws Exception {
        Member writer = student("신구대학교");
        Member a = student("신구대학교");
        long boardId = board(writer, "ALL", "FREE");
        long top = id(comment(a, boardId, "댓글", false, null));
        long reply = id(comment(writer, boardId, "답글", false, top));
        id(comment(a, boardId, "답글의 답글", false, reply));

        JsonNode comments = list(a, boardId);
        assertThat(comments.size()).isEqualTo(1);
        assertThat(comments.get(0).get("replies").size()).isEqualTo(2);
        assertThat(comments.get(0).get("replies").get(1).get("parentCommentId").asLong()).isEqualTo(top);
        assertThat(comments.get(0).get("member").get("schoolName").asText()).isEqualTo("신구대학교");
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(a))).andExpect(jsonPath("$.commentCount").value(3));
    }

    @Test
    void 비밀_게시판은_항상_익명_같은_글에서_번호_고정_글쓴이() throws Exception {
        Member writer = student("신구대학교");
        Member a = student("신구대학교");
        Member b = student("신구대학교");
        long boardId = board(writer, "SCHOOL", "SECRET");
        comment(a, boardId, "첫 댓글", false, null).andExpect(jsonPath("$.writerLabel").value("익명1")).andExpect(jsonPath("$.member").doesNotExist());
        comment(writer, boardId, "글쓴이 댓글", null, null).andExpect(jsonPath("$.writerLabel").value("글쓴이"));
        comment(b, boardId, "둘째", null, null).andExpect(jsonPath("$.writerLabel").value("익명2"));
        comment(a, boardId, "다시", null, null).andExpect(jsonPath("$.writerLabel").value("익명1"));

        JsonNode comments = list(b, boardId);
        assertThat(comments.findValuesAsText("writerLabel")).containsExactly("익명1", "글쓴이", "익명2", "익명1");
        assertThat(comments.findValues("mine").stream().map(JsonNode::asBoolean)).containsExactly(false, false, true, false);
        assertThat(comments.toString()).doesNotContain("\"name\"");
    }

    @Test
    void 권한_다른_학교_미인증_연락처() throws Exception {
        Member writer = student("신구대학교");
        long schoolBoard = board(writer, "SCHOOL", "FREE");
        Member snu = student("서울대학교");
        mockMvc.perform(get("/boards/" + schoolBoard + "/comments").header("Authorization", testMembers.bearer(snu))).andExpect(status().isForbidden());
        comment(snu, schoolBoard, "x", null, null).andExpect(status().isForbidden());

        long allBoard = board(writer, "ALL", "FREE");
        comment(testMembers.createUnverified(), allBoard, "x", null, null).andExpect(status().isForbidden());   // 학교 인증 전
        comment(snu, allBoard, "카톡 abc123 주세요", null, null).andExpect(status().isBadRequest());
        comment(snu, allBoard, " ", null, null).andExpect(status().isBadRequest());
        comment(snu, allBoard, "가".repeat(1001), null, null).andExpect(status().isBadRequest());
        comment(snu, allBoard, "다른 학교도 전체 게시판엔 OK https://news.naver.com/a", null, null).andExpect(status().isCreated());
    }

    @Test
    void 지운_댓글은_답글이_있으면_자리만_없으면_안_보임() throws Exception {
        Member writer = student("신구대학교");
        Member a = student("신구대학교");
        long boardId = board(writer, "ALL", "FREE");
        long withReply = id(comment(a, boardId, "답글 달린 댓글", false, null));
        id(comment(writer, boardId, "답글", false, withReply));
        long alone = id(comment(a, boardId, "혼자", false, null));

        mockMvc.perform(delete("/boards/" + boardId + "/comments/" + withReply).header("Authorization", testMembers.bearer(writer))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/boards/" + boardId + "/comments/" + withReply).header("Authorization", testMembers.bearer(a))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/boards/" + boardId + "/comments/" + alone).header("Authorization", testMembers.bearer("ROLE_ADMIN"))).andExpect(status().isNoContent());

        JsonNode comments = list(writer, boardId);
        assertThat(comments.size()).isEqualTo(1);
        assertThat(comments.get(0).get("deleted").asBoolean()).isTrue();
        assertThat(comments.get(0).get("content").isNull()).isTrue();
        assertThat(comments.get(0).get("replies").size()).isEqualTo(1);
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(a))).andExpect(jsonPath("$.commentCount").value(1));
        comment(writer, boardId, "지운 댓글에 답글", null, withReply).andExpect(status().isNotFound());

        // 30일 지나면: 혼자인 댓글은 완전 삭제, 답글 달린 댓글은 내용만 비움
        jdbcTemplate.update("UPDATE board_comment SET delete_date = DATE_SUB(NOW(), INTERVAL 31 DAY) WHERE board_id = ? AND status = 'DELETED'", boardId);
        boardCommentService.purgeDeleted();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM board_comment WHERE board_comment_id = ?", Integer.class, alone)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT content FROM board_comment WHERE board_comment_id = ?", String.class, withReply)).isEmpty();
    }

    @Test
    void 탈퇴하면_내_댓글은_삭제_다른_사람_답글이_달린_댓글은_자리만() throws Exception {
        Member writer = student("신구대학교");
        Member leaving = student("신구대학교");
        long boardId = board(writer, "ALL", "FREE");
        long withReply = id(comment(leaving, boardId, "답글 달릴 댓글", false, null));
        id(comment(writer, boardId, "남의 답글", false, withReply));
        long onlyMine = id(comment(leaving, boardId, "내 답글만 달린 댓글", false, null));
        id(comment(leaving, boardId, "내 답글", false, onlyMine));

        mockMvc.perform(delete("/admin/members/" + leaving.getMemberNo()).header("Authorization", testMembers.bearer("ROLE_ADMIN")))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM board_comment WHERE board_comment_id = ?", Integer.class, onlyMine)).isZero();
        assertThat(jdbcTemplate.queryForMap("SELECT content, status FROM board_comment WHERE board_comment_id = ?", withReply))
                .containsEntry("content", "").containsEntry("status", "DELETED");
        JsonNode comments = list(writer, boardId);
        assertThat(comments.size()).isEqualTo(1);
        assertThat(comments.get(0).get("deleted").asBoolean()).isTrue();
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(writer))).andExpect(jsonPath("$.commentCount").value(1));
    }

    // U8: 탈퇴해도 남의 글의 익명 번호 행은 남겨서, 그 글의 다음 사람이 같은 번호를 받지 않음
    @Test
    void 익명3이_탈퇴해도_다음_사람은_익명4를_받는다() throws Exception {
        Member writer = student("신구대학교");
        Member a = student("신구대학교");
        Member b = student("신구대학교");
        Member leaver = testMembers.create("ROLE_USER", java.time.LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        Member next = student("신구대학교");
        long boardId = board(writer, "ALL", "FREE");
        comment(a, boardId, "하나", true, null).andExpect(jsonPath("$.writerLabel").value("익명1"));
        comment(b, boardId, "둘", true, null).andExpect(jsonPath("$.writerLabel").value("익명2"));
        comment(leaver, boardId, "셋", true, null).andExpect(jsonPath("$.writerLabel").value("익명3"));

        mockMvc.perform(post("/members/my/withdraw").header("Authorization", testMembers.bearer(leaver))
                .contentType(MediaType.APPLICATION_JSON).content("{\"pwd\":\"abcd1234\"}")).andExpect(status().isNoContent());

        comment(next, boardId, "넷", true, null).andExpect(jsonPath("$.writerLabel").value("익명4"));
        comment(a, boardId, "하나 다시", true, null).andExpect(jsonPath("$.writerLabel").value("익명1"));
        assertThat(list(next, boardId).findValuesAsText("writerLabel")).containsExactly("익명1", "익명2", "익명4", "익명1");
    }
}
