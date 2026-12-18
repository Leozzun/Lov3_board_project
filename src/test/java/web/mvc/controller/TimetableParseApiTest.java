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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import web.mvc.domain.Member;
import web.mvc.support.TestMembers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U4-4: 시간표 글 붙여넣기 → AI 초안(저장 안 함), 가리기, 회원 한도, 실패 처리, batch 저장(전부 또는 하나도)
@SpringBootTest(properties = {"ai.limit.timetable-text-per-member=3", "ai.limit.timetable-text-per-admin=5"})
@AutoConfigureMockMvc
class TimetableParseApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @MockBean private LambdaClient lambdaClient;

    private final List<Long> members = new ArrayList<>();
    private static final String TEXT = "자료구조 김교수 월 09:00-10:15 공학관101 홍길동 20261234 010-1234-5678";

    @AfterEach
    void cleanUp() {
        for (Long no : members) {
            jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", no);
            jdbcTemplate.update("DELETE FROM member_daily_usage WHERE member_no = ?", no);
        }
        jdbcTemplate.update("DELETE FROM ai_daily_usage WHERE feature LIKE 'TIMETABLE_TEXT%'");
        members.clear();
        testMembers.cleanUp();
    }

    private Member student() {
        Member m = testMembers.create("ROLE_USER");
        members.add(m.getMemberNo());
        return m;
    }

    private ResultActions json(MockHttpServletRequestBuilder builder, Member member, Object body) throws Exception {
        return mockMvc.perform(builder.header("Authorization", testMembers.bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    // Lambda가 모델 출력(text)을 돌려준 것처럼
    private void lambdaReturns(String modelText) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("text", modelText, "inputTokens", 100, "outputTokens", 50));
        String envelope = objectMapper.writeValueAsString(Map.of("statusCode", 200, "body", body));
        given(lambdaClient.invoke(any(InvokeRequest.class))).willReturn(InvokeResponse.builder().statusCode(200).payload(SdkBytes.fromUtf8String(envelope)).build());
    }

    @Test
    void 초안을_돌려주고_저장하지_않으며_개인정보는_가려서_보낸다() throws Exception {
        Member me = student();
        lambdaReturns("{\"courses\":[{\"name\":\"자료구조\",\"professor\":\"김교수\",\"room\":\"공학관101\",\"credit\":3,"
                + "\"times\":[{\"day\":\"MON\",\"start\":\"09:00\",\"end\":\"10:15\"}],\"periods\":null}]}");

        json(post("/timetables/parse-text"), me, Map.of("text", TEXT)).andExpect(status().isOk())
                .andExpect(jsonPath("$.courses[0].name").value("자료구조"))
                .andExpect(jsonPath("$.courses[0].times[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$.courses[0].times[0].startTime").value("09:00:00"))
                .andExpect(jsonPath("$.courses[0].problems.length()").value(0))
                .andExpect(jsonPath("$.remainingToday").value(2));

        ArgumentCaptor<InvokeRequest> req = ArgumentCaptor.forClass(InvokeRequest.class);
        verify(lambdaClient).invoke(req.capture());
        String sent = req.getValue().payload().asUtf8String();
        assertThat(sent).contains("\"task\":\"timetable_parse\"", "\"mode\":\"text\"", "09:00-10:15", "[숫자]", "[전화]");
        assertThat(sent).doesNotContain("20261234", "010-1234-5678");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_semester WHERE member_no = ?", Integer.class, me.getMemberNo())).isZero();

        mockMvc.perform(get("/timetables/parse-text/usage").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.remainingToday").value(2)).andExpect(jsonPath("$.dailyLimit").value(3)).andExpect(jsonPath("$.maxChars").value(3000));
    }

    @Test
    void 글자_수_검사는_횟수에_안_세고_한도를_넘으면_429() throws Exception {
        Member me = student();
        json(post("/timetables/parse-text"), me, Map.of("text", "짧음")).andExpect(status().isBadRequest());
        json(post("/timetables/parse-text"), me, Map.of("text", "가".repeat(3001))).andExpect(status().isBadRequest());
        verify(lambdaClient, never()).invoke(any(InvokeRequest.class));

        lambdaReturns("{\"courses\":[]}");
        for (int i = 0; i < 3; i++) {
            json(post("/timetables/parse-text"), me, Map.of("text", TEXT)).andExpect(status().isOk());
        }
        json(post("/timetables/parse-text"), me, Map.of("text", TEXT)).andExpect(status().isTooManyRequests());
        mockMvc.perform(post("/timetables/parse-text").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"x\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void 시간_초과와_형식_오류는_503이고_Lambda까지_갔으면_횟수에_센다() throws Exception {
        Member me = student();
        given(lambdaClient.invoke(any(InvokeRequest.class))).willThrow(ApiCallTimeoutException.builder().message("timeout").build());
        json(post("/timetables/parse-text"), me, Map.of("text", TEXT)).andExpect(status().isServiceUnavailable());

        lambdaReturns("과목은 자료구조입니다");
        json(post("/timetables/parse-text"), me, Map.of("text", TEXT)).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("글을 정리하지 못했어요. 글을 줄이거나 직접 입력해 주세요."));
        // 지표용 실패 건수 (U8): 시간 초과·형식 오류를 따로
        for (String key : new String[]{"TIMETABLE_TEXT_TIMEOUT", "TIMETABLE_TEXT_FORMAT"}) {
            assertThat(jdbcTemplate.queryForObject("SELECT SUM(call_count) FROM ai_daily_usage WHERE feature = ?", Integer.class, key)).isEqualTo(1);
        }

        mockMvc.perform(get("/timetables/parse-text/usage").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.remainingToday").value(1));
    }

    @Test
    void 전체_하루_한도로_서버가_거절하면_회원_횟수는_되돌린다() throws Exception {
        Member me = student();
        jdbcTemplate.update("INSERT INTO ai_daily_usage (usage_date, feature, call_count) VALUES (CURDATE(), 'TIMETABLE_TEXT', 300) "
                + "ON DUPLICATE KEY UPDATE call_count = 300");
        json(post("/timetables/parse-text"), me, Map.of("text", TEXT)).andExpect(status().isTooManyRequests());
        verify(lambdaClient, never()).invoke(any(InvokeRequest.class));
        mockMvc.perform(get("/timetables/parse-text/usage").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.remainingToday").value(3));
    }

    @Test
    void 관리자는_글_정리_한도가_따로이고_전체_하루_한도에는_같이_센다() throws Exception {
        Member admin = testMembers.create("ROLE_ADMIN");
        members.add(admin.getMemberNo());
        Member me = student();
        lambdaReturns("{\"courses\":[]}");
        mockMvc.perform(get("/timetables/parse-text/usage").header("Authorization", testMembers.bearer(admin)))
                .andExpect(jsonPath("$.dailyLimit").value(5)).andExpect(jsonPath("$.remainingToday").value(5));
        for (int i = 0; i < 5; i++) {
            json(post("/timetables/parse-text"), admin, Map.of("text", TEXT)).andExpect(status().isOk()).andExpect(jsonPath("$.remainingToday").value(4 - i));
        }
        json(post("/timetables/parse-text"), admin, Map.of("text", TEXT)).andExpect(status().isTooManyRequests());
        // 회원 한도는 그대로 3
        mockMvc.perform(get("/timetables/parse-text/usage").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.dailyLimit").value(3)).andExpect(jsonPath("$.remainingToday").value(3));
        // 전체 하루 한도에 관리자 호출도 들어감
        assertThat(jdbcTemplate.queryForObject("SELECT SUM(call_count) FROM ai_daily_usage WHERE usage_date = CURDATE() AND feature = 'TIMETABLE_TEXT'", Integer.class)).isEqualTo(5);
        jdbcTemplate.update("UPDATE ai_daily_usage SET call_count = 300 WHERE usage_date = CURDATE() AND feature = 'TIMETABLE_TEXT'");
        jdbcTemplate.update("DELETE FROM member_daily_usage WHERE member_no = ?", admin.getMemberNo());
        json(post("/timetables/parse-text"), admin, Map.of("text", TEXT)).andExpect(status().isTooManyRequests());
        verify(lambdaClient, times(5)).invoke(any(InvokeRequest.class));
    }

    private static Map<String, Object> course(String name, Object... times) {
        Map<String, Object> c = new HashMap<>();
        c.put("name", name);
        c.put("times", List.of(times));
        return c;
    }

    @Test
    void batch는_전부_저장되거나_하나도_안_된다() throws Exception {
        Member me = student();
        Map<String, Object> ok = course("자료구조", Map.of("dayOfWeek", 1, "startTime", "09:00", "endTime", "10:15"));
        Map<String, Object> bad = course("운영체제", Map.of("dayOfWeek", 2, "startTime", "11:00", "endTime", "10:00"));

        json(post("/timetables/2027/SPRING/courses/batch"), me, Map.of("source", "AI_TEXT", "courses", List.of(ok, bad)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("2번째 과목: 끝 시각은 시작 시각보다 늦어야 해요."));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_semester WHERE member_no = ?", Integer.class, me.getMemberNo())).isZero();

        json(post("/timetables/2027/SPRING/courses/batch"), me, Map.of("source", "AI_TEXT", "courses", List.of(ok, course("온라인 교양"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courses.length()").value(2))
                .andExpect(jsonPath("$.courses[0].source").value("AI_TEXT"))
                .andExpect(jsonPath("$.courses[1].colorIndex").value(1));

        json(post("/timetables/2027/SPRING/courses/batch"), me, Map.of("source", "AI_VIDEO", "courses", List.of(ok))).andExpect(status().isBadRequest());
        json(post("/timetables/2027/SPRING/courses/batch"), me, Map.of("source", "AI_TEXT", "courses", List.of())).andExpect(status().isBadRequest());
        List<Object> many = new ArrayList<>();
        for (int i = 0; i < 29; i++) many.add(course("과목" + i));
        json(post("/timetables/2027/SPRING/courses/batch"), me, Map.of("source", "AI_TEXT", "courses", many))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("한 학기에 과목은 30개까지 넣을 수 있어요. (지금 2개, 저장하려는 29개)"));
    }
}
