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
import web.mvc.domain.Member;
import web.mvc.service.BoardService;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U3-3: 공감(글·댓글), 조회수 하루 1번·본인 제외, 인기글 점수
@SpringBootTest
@AutoConfigureMockMvc
class BoardLikeApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private BoardService boardService;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM board WHERE title LIKE 'u3l-%'");
        testMembers.cleanUp();
    }

    private Member student(String school) {
        return testMembers.verifySchool(testMembers.create("ROLE_USER"), school);
    }

    private long board(Member writer, String title, String scope, String type) throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("title", title);
        b.put("content", "내용");
        b.put("scope", scope);
        b.put("boardType", type);
        return objectMapper.readTree(mockMvc.perform(post("/boards").header("Authorization", testMembers.bearer(writer))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(b)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("boardId").asLong();
    }

    @Test
    void 글_공감은_한_사람_한_번_취소_가능_내_글은_불가() throws Exception {
        Member writer = student("신구대학교");
        Member a = student("신구대학교");
        long boardId = board(writer, "u3l-글", "ALL", "FREE");
        String bearer = testMembers.bearer(a);
        mockMvc.perform(post("/boards/" + boardId + "/likes").header("Authorization", bearer))
                .andExpect(jsonPath("$.liked").value(true)).andExpect(jsonPath("$.likeCount").value(1));
        mockMvc.perform(post("/boards/" + boardId + "/likes").header("Authorization", bearer))
                .andExpect(jsonPath("$.likeCount").value(1));                       // 두 번 눌러도 1
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", bearer))
                .andExpect(jsonPath("$.liked").value(true)).andExpect(jsonPath("$.likeCount").value(1));
        mockMvc.perform(get("/boards").header("Authorization", bearer))
                .andExpect(jsonPath("$.content[?(@.boardId == " + boardId + ")].liked").value(true));
        mockMvc.perform(delete("/boards/" + boardId + "/likes").header("Authorization", bearer))
                .andExpect(jsonPath("$.liked").value(false)).andExpect(jsonPath("$.likeCount").value(0));
        mockMvc.perform(delete("/boards/" + boardId + "/likes").header("Authorization", bearer)).andExpect(jsonPath("$.likeCount").value(0));

        mockMvc.perform(post("/boards/" + boardId + "/likes").header("Authorization", testMembers.bearer(writer))).andExpect(status().isBadRequest());
        mockMvc.perform(post("/boards/" + boardId + "/likes").header("Authorization", testMembers.bearer(testMembers.createUnverified()))).andExpect(status().isForbidden());  // 학교 인증 전
        long schoolBoard = board(writer, "u3l-학교", "SCHOOL", "FREE");
        mockMvc.perform(post("/boards/" + schoolBoard + "/likes").header("Authorization", testMembers.bearer(student("서울대학교")))).andExpect(status().isForbidden());
    }

    @Test
    void 댓글_공감과_목록의_liked() throws Exception {
        Member writer = student("신구대학교");
        Member a = student("신구대학교");
        long boardId = board(writer, "u3l-댓글", "ALL", "FREE");
        long commentId = objectMapper.readTree(mockMvc.perform(post("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(writer))
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"댓글\"}")).andReturn().getResponse().getContentAsString()).get("commentId").asLong();
        mockMvc.perform(post("/boards/" + boardId + "/comments/" + commentId + "/likes").header("Authorization", testMembers.bearer(writer))).andExpect(status().isBadRequest());
        mockMvc.perform(post("/boards/" + boardId + "/comments/" + commentId + "/likes").header("Authorization", testMembers.bearer(a)))
                .andExpect(jsonPath("$.likeCount").value(1));
        mockMvc.perform(get("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(a)))
                .andExpect(jsonPath("$[0].likeCount").value(1)).andExpect(jsonPath("$[0].liked").value(true));
        mockMvc.perform(get("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(writer)))
                .andExpect(jsonPath("$[0].liked").value(false));
    }

    @Test
    void 조회수는_같은_회원_하루_한_번_본인_글은_안_셈_지난_기록_정리() throws Exception {
        Member writer = student("신구대학교");
        long boardId = board(writer, "u3l-조회", "ALL", "FREE");
        String a = testMembers.bearer(student("신구대학교"));
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(writer))).andExpect(jsonPath("$.viewCount").value(0));
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", a)).andExpect(jsonPath("$.viewCount").value(1));
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", a)).andExpect(jsonPath("$.viewCount").value(1));
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(student("서울대학교")))).andExpect(jsonPath("$.viewCount").value(2));

        jdbcTemplate.update("UPDATE board_view SET view_date = DATE_SUB(CURDATE(), INTERVAL 1 DAY) WHERE board_id = ?", boardId);
        boardService.purgeOldViews();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM board_view WHERE board_id = ?", Integer.class, boardId)).isZero();
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", a)).andExpect(jsonPath("$.viewCount").value(3));   // 다음 날은 다시 셈
    }

    @Test
    void 인기글은_점수_순_최대_3개_7일_학교와_전체_따로() throws Exception {
        jdbcTemplate.update("UPDATE board SET reg_date = DATE_SUB(NOW(), INTERVAL 30 DAY) WHERE title NOT LIKE 'u3l-%'");  // 다른 테스트 글이 섞이지 않게
        Member writer = student("신구대학교");
        long low = board(writer, "u3l-낮음", "ALL", "FREE");
        long likes = board(writer, "u3l-공감2", "ALL", "FREE");        // 2×3 = 6
        long comments = board(writer, "u3l-댓글2", "ALL", "FREE");     // 2×2 = 4 + 조회 0
        long views = board(writer, "u3l-조회50", "ALL", "FREE");       // 50×0.1 = 5
        long old = board(writer, "u3l-오래됨", "ALL", "FREE");
        long school = board(writer, "u3l-학교비밀", "SCHOOL", "SECRET");
        jdbcTemplate.update("UPDATE board SET like_count = 2 WHERE board_id = ?", likes);
        jdbcTemplate.update("UPDATE board SET comment_count = 2 WHERE board_id = ?", comments);
        jdbcTemplate.update("UPDATE board SET view_count = 50 WHERE board_id = ?", views);
        jdbcTemplate.update("UPDATE board SET like_count = 100, reg_date = DATE_SUB(NOW(), INTERVAL 8 DAY) WHERE board_id = ?", old);
        jdbcTemplate.update("UPDATE board SET like_count = 1 WHERE board_id = ?", school);

        String bearer = testMembers.bearer(student("신구대학교"));
        JsonNode all = objectMapper.readTree(mockMvc.perform(get("/boards/popular").header("Authorization", bearer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        List<Long> ids = all.findValues("boardId").stream().map(JsonNode::asLong).toList();
        assertThat(ids).containsExactly(likes, views, comments);       // 6 > 5 > 4, 낮음·8일 지난 글·학교 글 제외
        assertThat(ids).doesNotContain(low, old, school);

        mockMvc.perform(get("/boards/popular").param("scope", "SCHOOL").header("Authorization", bearer))
                .andExpect(jsonPath("$[0].boardId").value(school)).andExpect(jsonPath("$[0].member").doesNotExist());
        mockMvc.perform(get("/boards/popular").param("scope", "SCHOOL").header("Authorization", testMembers.bearer(testMembers.createUnverified()))).andExpect(status().isForbidden());
    }

    @Test
    void 탈퇴하면_공감_조회_기록이_지워지고_공감_수를_다시_셈() throws Exception {
        Member writer = student("신구대학교");
        Member leaving = student("신구대학교");
        Member staying = student("신구대학교");
        long boardId = board(writer, "u3l-탈퇴", "ALL", "FREE");
        long commentId = objectMapper.readTree(mockMvc.perform(post("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(writer))
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"댓글\"}")).andReturn().getResponse().getContentAsString()).get("commentId").asLong();
        for (Member m : List.of(leaving, staying)) {
            String bearer = testMembers.bearer(m);
            mockMvc.perform(get("/boards/" + boardId).header("Authorization", bearer)).andExpect(status().isOk());
            mockMvc.perform(post("/boards/" + boardId + "/likes").header("Authorization", bearer)).andExpect(status().isOk());
            mockMvc.perform(post("/boards/" + boardId + "/comments/" + commentId + "/likes").header("Authorization", bearer)).andExpect(status().isOk());
        }

        mockMvc.perform(delete("/admin/members/" + leaving.getMemberNo()).header("Authorization", testMembers.bearer("ROLE_ADMIN")))
                .andExpect(status().isNoContent());

        for (String table : List.of("board_like", "board_comment_like", "board_view")) {
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE member_no = ?", Integer.class, leaving.getMemberNo()))
                    .as(table).isZero();
        }
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM board_view WHERE member_no = ?", Integer.class, staying.getMemberNo())).isEqualTo(1);
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(writer))).andExpect(jsonPath("$.likeCount").value(1));
        mockMvc.perform(get("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(writer))).andExpect(jsonPath("$[0].likeCount").value(1));
    }
}
