package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.domain.Member;
import web.mvc.service.BoardService;
import web.mvc.service.MemberService;
import web.mvc.service.TimetableService;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U6 홈: 한 섹션이 실패해도 200, 그 섹션만 error=UNAVAILABLE, 나머지 섹션은 정상 (홈은 트랜잭션으로 묶지 않음)
@SpringBootTest(properties = "spring.jpa.open-in-view=false")
@AutoConfigureMockMvc
class HomeSectionFailureTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private MeetingFixtures fx;
    @Autowired private TestMembers testMembers;

    @SpyBean private BoardService boardService;
    @SpyBean private TimetableService timetableService;
    @SpyBean private MemberService memberService;

    @AfterEach
    void cleanUp() {
        reset(boardService, timetableService, memberService);
        fx.cleanUp();
    }

    private JsonNode home(Member m) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/home").header("Authorization", testMembers.bearer(m)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void 인기글이_실패해도_나머지는_정상() throws Exception {
        doThrow(new IllegalStateException("DB 오류")).when(boardService).getPopular(any(), any(), anyLong());
        JsonNode h = home(fx.applicant("신구대학교", "MALE", "컴소과"));
        assertThat(h.get("popular").get("error").asText()).isEqualTo("UNAVAILABLE");
        assertThat(h.get("popular").get("data").isNull()).isTrue();
        for (String s : List.of("profile", "timetable", "myMeetings", "openMeetings", "boardPreview")) {
            assertThat(h.get(s).get("error").isNull()).as(s).isTrue();
            assertThat(h.get(s).get("data").isNull()).as(s).isFalse();
        }
    }

    @Test
    void 시간표가_실패해도_나머지는_정상() throws Exception {
        doThrow(new IllegalStateException("DB 오류")).when(timetableService).getToday(anyLong(), any());
        JsonNode h = home(fx.applicant("신구대학교", "MALE", "컴소과"));
        assertThat(h.get("timetable").get("error").asText()).isEqualTo("UNAVAILABLE");
        for (String s : List.of("profile", "myMeetings", "openMeetings", "popular", "boardPreview")) {
            assertThat(h.get(s).get("error").isNull()).as(s).isTrue();
        }
    }

    @Test
    void 프로필이_실패해도_나머지는_정상() throws Exception {
        doThrow(new IllegalStateException("S3 오류")).when(memberService).getHomeProfile(anyLong());
        JsonNode h = home(fx.applicant("신구대학교", "MALE", "컴소과"));
        assertThat(h.get("profile").get("error").asText()).isEqualTo("UNAVAILABLE");
        for (String s : List.of("timetable", "myMeetings", "openMeetings", "popular", "boardPreview")) {
            assertThat(h.get(s).get("error").isNull()).as(s).isTrue();
        }
    }

    @Test
    void 게시판_미리보기가_실패해도_나머지는_정상() throws Exception {
        doThrow(new IllegalStateException("DB 오류")).when(boardService).getSchoolPreview(anyLong(), any());
        JsonNode h = home(fx.applicant("신구대학교", "MALE", "컴소과"));
        assertThat(h.get("boardPreview").get("error").asText()).isEqualTo("UNAVAILABLE");
        for (String s : List.of("profile", "timetable", "myMeetings", "openMeetings", "popular")) {
            assertThat(h.get(s).get("error").isNull()).as(s).isTrue();
        }
    }
}
