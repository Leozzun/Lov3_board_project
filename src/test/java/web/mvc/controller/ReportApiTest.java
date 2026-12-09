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
import web.mvc.service.ReportService;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U3-4: 신고, 학교 인증 회원 3명 자동 숨김, 관리자 처리, 익명 작성자 확인·열람 기록, 탈퇴
@SpringBootTest
@AutoConfigureMockMvc
class ReportApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ReportService reportService;

    private final List<Long> members = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (Long no : members) {
            jdbcTemplate.update("DELETE FROM report WHERE member_no = ? OR (target_type = 'MEMBER' AND target_id = ?)", no, no);
            jdbcTemplate.update("DELETE FROM anonymous_reveal_log WHERE admin_member_no = ?", no);
        }
        members.clear();
        jdbcTemplate.update("DELETE FROM board WHERE title LIKE 'u3r-%'");
        testMembers.cleanUp();
    }

    private Member track(Member m) {
        members.add(m.getMemberNo());
        return m;
    }

    private Member student(String school) {
        return track(testMembers.verifySchool(testMembers.create("ROLE_USER"), school));
    }

    private Member admin() {
        return track(testMembers.create("ROLE_ADMIN"));
    }

    private long board(Member writer, String scope, String type, boolean anonymous) throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("title", "u3r-글");
        b.put("content", "내용");
        b.put("scope", scope);
        b.put("boardType", type);
        b.put("anonymous", anonymous);
        return objectMapper.readTree(mockMvc.perform(post("/boards").header("Authorization", testMembers.bearer(writer))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(b)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("boardId").asLong();
    }

    private long comment(Member writer, long boardId, boolean anonymous) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/boards/" + boardId + "/comments").header("Authorization", testMembers.bearer(writer))
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"댓글\",\"anonymous\":" + anonymous + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("commentId").asLong();
    }

    private ResultActions report(Member reporter, String type, long id, String reason, String detail) throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("targetType", type);
        b.put("targetId", id);
        b.put("reason", reason);
        if (detail != null) b.put("detail", detail);
        return mockMvc.perform(post("/reports").header("Authorization", testMembers.bearer(reporter))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(b)));
    }

    private ResultActions handle(Member admin, String type, long id, String action) throws Exception {
        return mockMvc.perform(post("/admin/reports/handle").header("Authorization", testMembers.bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetType\":\"" + type + "\",\"targetId\":" + id + ",\"action\":\"" + action + "\"}"));
    }

    private ResultActions reveal(Member admin, String type, long id, String reason) throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("targetType", type);
        b.put("targetId", id);
        b.put("reason", reason);
        return mockMvc.perform(post("/admin/reports/reveal").header("Authorization", testMembers.bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(b)));
    }

    private JsonNode adminList(Member admin, String status) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/admin/reports").param("status", status).header("Authorization", testMembers.bearer(admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode row(JsonNode list, String type, long id) {
        for (JsonNode n : list) {
            if (type.equals(n.get("targetType").asText()) && n.get("targetId").asLong() == id) return n;
        }
        return null;
    }

    private String boardStatus(long boardId) {
        return jdbcTemplate.queryForObject("SELECT status FROM board WHERE board_id = ?", String.class, boardId);
    }

    @Test
    void 학교_인증_회원_3명이_신고하면_글_자동_숨김_인증_전_회원은_기록만() throws Exception {
        Member writer = student("신구대학교");
        long boardId = board(writer, "ALL", "FREE", false);

        report(writer, "BOARD", boardId, "ABUSE", null).andExpect(status().isBadRequest());                 // 내 글
        Member a = student("신구대학교");
        report(a, "BOARD", boardId, "ABUSE", null).andExpect(status().isCreated());
        report(a, "BOARD", boardId, "CONTACT", null).andExpect(status().isConflict());                     // 같은 사람은 1번
        report(student("서울대학교"), "BOARD", boardId, "ETC", null).andExpect(status().isBadRequest());     // 기타는 내용 필수
        report(student("서울대학교"), "BOARD", boardId, "WHATEVER", null).andExpect(status().isBadRequest());
        report(track(testMembers.createUnverified()), "BOARD", boardId, "ABUSE", null).andExpect(status().isForbidden());  // 인증 전 계정은 신고도 못 함
        report(admin(), "BOARD", boardId, "ABUSE", null).andExpect(status().isCreated());                         // 학교 인증 없는 관리자: 기록만
        report(student("서울대학교"), "BOARD", boardId, "ETC", "광고 글이에요").andExpect(status().isCreated());
        assertThat(boardStatus(boardId)).isEqualTo("ACTIVE");                                                    // 인증 회원 2명

        report(student("신구대학교"), "BOARD", boardId, "SEXUAL", null).andExpect(status().isCreated());
        assertThat(boardStatus(boardId)).isEqualTo("HIDDEN");                                                    // 인증 회원 3명

        String other = testMembers.bearer(student("신구대학교"));
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", other)).andExpect(status().isNotFound());
        mockMvc.perform(get("/boards").header("Authorization", other))
                .andExpect(jsonPath("$.content[?(@.boardId == " + boardId + ")]").isEmpty());
        mockMvc.perform(get("/boards/my").header("Authorization", testMembers.bearer(writer)))
                .andExpect(jsonPath("$[0].boardId").value(boardId)).andExpect(jsonPath("$[0].hidden").value(true));

        Member admin = admin();
        JsonNode row = row(adminList(admin, "PENDING"), "BOARD", boardId);
        assertThat(row).isNotNull();
        assertThat(row.get("reportCount").asInt()).isEqualTo(4);
        assertThat(row.get("countedCount").asInt()).isEqualTo(3);
        assertThat(row.get("targetStatus").asText()).isEqualTo("HIDDEN");
        assertThat(row.get("writerNo").asLong()).isEqualTo(writer.getMemberNo());
        assertThat(row.findValuesAsText("detail")).contains("광고 글이에요");
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer(admin))).andExpect(status().isOk());  // 관리자는 숨긴 글도 봄
    }

    @Test
    void 관리자_복구하면_다시_보이고_처리_완료_새_신고가_다시_쌓여야_숨김() throws Exception {
        Member writer = student("신구대학교");
        long boardId = board(writer, "ALL", "FREE", false);
        for (int i = 0; i < 3; i++) report(student("신구대학교"), "BOARD", boardId, "ABUSE", null).andExpect(status().isCreated());
        assertThat(boardStatus(boardId)).isEqualTo("HIDDEN");

        Member admin = admin();
        handle(admin, "BOARD", boardId, "RESTORE").andExpect(status().isNoContent());
        assertThat(boardStatus(boardId)).isEqualTo("ACTIVE");
        assertThat(row(adminList(admin, "PENDING"), "BOARD", boardId)).isNull();
        assertThat(row(adminList(admin, "HANDLED"), "BOARD", boardId).get("handledAction").asText()).isEqualTo("RESTORE");

        report(student("신구대학교"), "BOARD", boardId, "ABUSE", null).andExpect(status().isCreated());     // 처리 전 1명
        assertThat(boardStatus(boardId)).isEqualTo("ACTIVE");

        handle(admin, "BOARD", boardId, "DELETE").andExpect(status().isNoContent());
        assertThat(boardStatus(boardId)).isEqualTo("DELETED");
        assertThat(jdbcTemplate.queryForObject("SELECT delete_date IS NOT NULL FROM board WHERE board_id = ?", Boolean.class, boardId)).isTrue();

        handle(admin, "BOARD", 999_999_999L, "HIDE").andExpect(status().isNotFound());                      // 신고 안 된 대상
        handle(admin, "BOARD", boardId, "BAN").andExpect(status().isBadRequest());
        mockMvc.perform(get("/admin/reports").header("Authorization", testMembers.bearer(writer))).andExpect(status().isForbidden());
    }

    @Test
    void 댓글_자동_숨김은_댓글_수에서_빠지고_복구하면_돌아옴() throws Exception {
        Member writer = student("신구대학교");
        long boardId = board(writer, "ALL", "FREE", false);
        Member commenter = student("신구대학교");
        long commentId = comment(commenter, boardId, false);
        report(commenter, "COMMENT", commentId, "ABUSE", null).andExpect(status().isBadRequest());           // 내 댓글
        for (int i = 0; i < 3; i++) report(student("신구대학교"), "COMMENT", commentId, "ABUSE", null).andExpect(status().isCreated());

        String viewer = testMembers.bearer(writer);
        mockMvc.perform(get("/boards/" + boardId + "/comments").header("Authorization", viewer)).andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", viewer)).andExpect(jsonPath("$.commentCount").value(0));
        report(student("신구대학교"), "COMMENT", commentId, "ABUSE", null).andExpect(status().isNotFound());   // 숨긴 댓글은 신고 불가

        Member admin = admin();
        JsonNode row = row(adminList(admin, "PENDING"), "COMMENT", commentId);
        assertThat(row.get("boardId").asLong()).isEqualTo(boardId);
        assertThat(row.get("content").asText()).isEqualTo("댓글");
        handle(admin, "COMMENT", commentId, "RESTORE").andExpect(status().isNoContent());
        mockMvc.perform(get("/boards/" + boardId + "/comments").header("Authorization", viewer)).andExpect(jsonPath("$[0].commentId").value(commentId));
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", viewer)).andExpect(jsonPath("$.commentCount").value(1));

        report(student("신구대학교"), "COMMENT", commentId, "ABUSE", null).andExpect(status().isCreated());
        handle(admin, "COMMENT", commentId, "DELETE").andExpect(status().isNoContent());
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", viewer)).andExpect(jsonPath("$.commentCount").value(0));
    }

    @Test
    void 다른_학교_글은_신고_불가_사용자_신고는_문제_없음으로만_처리() throws Exception {
        Member writer = student("신구대학교");
        long schoolBoard = board(writer, "SCHOOL", "FREE", false);
        report(student("서울대학교"), "BOARD", schoolBoard, "ABUSE", null).andExpect(status().isForbidden());

        Member reporter = student("서울대학교");
        report(reporter, "MEMBER", reporter.getMemberNo(), "IMPERSONATION", null).andExpect(status().isBadRequest());   // 나 자신
        report(reporter, "MEMBER", writer.getMemberNo(), "IMPERSONATION", null).andExpect(status().isCreated());
        Member admin = admin();
        JsonNode row = row(adminList(admin, "PENDING"), "MEMBER", writer.getMemberNo());
        assertThat(row.get("writerName").asText()).isEqualTo(writer.getName());
        handle(admin, "MEMBER", writer.getMemberNo(), "HIDE").andExpect(status().isBadRequest());
        handle(admin, "MEMBER", writer.getMemberNo(), "DISMISS").andExpect(status().isNoContent());
        assertThat(row(adminList(admin, "PENDING"), "MEMBER", writer.getMemberNo())).isNull();
    }

    @Test
    void 익명_작성자_확인은_신고된_익명_글_댓글만_사유_필수_열람_기록() throws Exception {
        Member writer = student("신구대학교");
        long anonymousBoard = board(writer, "SCHOOL", "SECRET", true);
        long namedBoard = board(writer, "ALL", "FREE", false);
        Member commenter = student("신구대학교");
        long anonymousComment = comment(commenter, anonymousBoard, true);
        Member admin = admin();

        reveal(admin, "BOARD", anonymousBoard, "욕설 신고 확인").andExpect(status().isNotFound());           // 신고 전
        report(student("신구대학교"), "BOARD", anonymousBoard, "ABUSE", null).andExpect(status().isCreated());
        report(student("신구대학교"), "BOARD", namedBoard, "ABUSE", null).andExpect(status().isCreated());
        report(student("신구대학교"), "COMMENT", anonymousComment, "ABUSE", null).andExpect(status().isCreated());

        JsonNode row = row(adminList(admin, "PENDING"), "BOARD", anonymousBoard);
        assertThat(row.get("anonymous").asBoolean()).isTrue();
        assertThat(row.get("writerNo").isNull()).isTrue();                                                  // 목록에는 익명 작성자 없음

        reveal(admin, "BOARD", anonymousBoard, "  ").andExpect(status().isBadRequest());                   // 사유 필수
        reveal(admin, "BOARD", namedBoard, "확인").andExpect(status().isBadRequest());                      // 실명 글
        reveal(admin, "MEMBER", writer.getMemberNo(), "확인").andExpect(status().isBadRequest());
        reveal(admin, "BOARD", anonymousBoard, "욕설 신고 확인").andExpect(status().isOk())
                .andExpect(jsonPath("$.writerNo").value(writer.getMemberNo())).andExpect(jsonPath("$.schoolName").value("신구대학교"));
        reveal(admin, "COMMENT", anonymousComment, "댓글 신고 확인").andExpect(status().isOk())
                .andExpect(jsonPath("$.writerNo").value(commenter.getMemberNo()));
        mockMvc.perform(post("/admin/reports/reveal").header("Authorization", testMembers.bearer(writer))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());

        JsonNode logs = objectMapper.readTree(mockMvc.perform(get("/admin/reports/reveal-logs").header("Authorization", testMembers.bearer(admin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(logs.get(0).get("targetType").asText()).isEqualTo("COMMENT");
        assertThat(logs.get(0).get("adminNo").asLong()).isEqualTo(admin.getMemberNo());
        assertThat(logs.get(1).get("reason").asText()).isEqualTo("욕설 신고 확인");
        assertThat(logs.get(1).get("writerNo").asLong()).isEqualTo(writer.getMemberNo());
    }

    @Test
    void 탈퇴하면_내가_한_신고와_지워진_내_글의_신고가_정리됨_열람_기록은_남음() throws Exception {
        Member writer = student("신구대학교");
        long boardId = board(writer, "ALL", "FREE", true);
        Member reporter = student("신구대학교");
        report(reporter, "BOARD", boardId, "ABUSE", null).andExpect(status().isCreated());
        report(reporter, "MEMBER", writer.getMemberNo(), "ABUSE", null).andExpect(status().isCreated());
        Member other = student("신구대학교");
        long otherBoard = board(other, "ALL", "FREE", false);
        report(writer, "BOARD", otherBoard, "ABUSE", null).andExpect(status().isCreated());
        Member admin = admin();
        reveal(admin, "BOARD", boardId, "확인").andExpect(status().isOk());

        mockMvc.perform(delete("/admin/members/" + writer.getMemberNo()).header("Authorization", testMembers.bearer(admin)))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM report WHERE member_no = ?", Integer.class, writer.getMemberNo())).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM report WHERE target_type = 'MEMBER' AND target_id = ?", Integer.class, writer.getMemberNo())).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM report WHERE target_type = 'BOARD' AND target_id = ?", Integer.class, boardId)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM anonymous_reveal_log WHERE writer_member_no = ?", Integer.class, writer.getMemberNo())).isEqualTo(1);

        // 30일 정리로 지워진 댓글의 신고도 04:30에 정리
        long commentId = comment(other, otherBoard, false);
        report(reporter, "COMMENT", commentId, "ABUSE", null).andExpect(status().isCreated());
        jdbcTemplate.update("DELETE FROM board_comment WHERE board_comment_id = ?", commentId);
        reportService.purgeOrphans();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM report WHERE target_type = 'COMMENT' AND target_id = ?", Integer.class, commentId)).isZero();
    }
}
