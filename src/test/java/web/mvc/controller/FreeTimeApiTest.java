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
import web.mvc.domain.Member;
import web.mvc.service.FreeTimeService;
import web.mvc.support.TestMembers;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U4-2: 빈 시간 API(내 것만, 과목 내용 없음), 미팅 경고 hasClassAt(실제 시각 비교, 날짜 → 학기)
@SpringBootTest
@AutoConfigureMockMvc
class FreeTimeApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private FreeTimeService freeTimeService;

    private final List<Long> members = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (Long no : members) jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", no);
        members.clear();
        testMembers.cleanUp();
    }

    private Member student() {
        Member m = testMembers.create("ROLE_USER");
        members.add(m.getMemberNo());
        return m;
    }

    private void addCourse(Member m, String term, String name, Object... times) throws Exception {
        mockMvc.perform(post("/timetables/2027/" + term + "/courses").header("Authorization", testMembers.bearer(m))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", name, "room", "공학관 101", "professor", "김교수", "times", List.of(times)))))
                .andExpect(status().isCreated());
    }

    private static Map<String, Object> time(int day, String start, String end) {
        return Map.of("dayOfWeek", day, "startTime", start, "endTime", end);
    }

    @Test
    void 내_빈_시간만_과목_내용_없이() throws Exception {
        Member me = student();
        Member other = student();
        addCourse(me, "SPRING", "자료구조", time(1, "10:15", "11:30"));
        addCourse(me, "SPRING", "온라인 교양");                                   // 시간 없음 → 영향 없음
        addCourse(other, "SPRING", "남의 과목", time(1, "13:00", "15:00"));        // 남의 수업은 안 섞임

        String body = mockMvc.perform(get("/timetables/2027/SPRING/free").header("Authorization", testMembers.bearer(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasTimetable").value(true))
                .andExpect(jsonPath("$.rules.unitMinutes").value(30))
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.days[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$.days[0].free[0].start").value("09:00:00"))
                .andExpect(jsonPath("$.days[0].free[0].end").value("10:00:00"))
                .andExpect(jsonPath("$.days[0].free[1].start").value("11:30:00"))
                .andExpect(jsonPath("$.days[0].free[1].end").value("22:00:00"))
                .andExpect(jsonPath("$.days[5].free[0].start").value("10:00:00"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("자료구조", "공학관", "김교수", "\"name\"", "\"room\"", "\"professor\"");

        mockMvc.perform(get("/timetables/2027/FALL/free").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.hasTimetable").value(false))
                .andExpect(jsonPath("$.days[0].free[0].start").value("09:00:00"));
        mockMvc.perform(get("/timetables/2027/SPRING/free")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/timetables/2027/AUTUMN/free").header("Authorization", testMembers.bearer(me))).andExpect(status().isBadRequest());
    }

    @Test
    void 미팅_경고는_실제_시작_끝_시각으로_비교() throws Exception {
        Member me = student();
        addCourse(me, "SPRING", "A", time(1, "09:00", "10:15"), time(1, "13:00", "14:00"));
        LocalDateTime monday = LocalDateTime.of(2027, 4, 5, 0, 0);               // 2027-04-05 월요일, 1학기

        assertThat(freeTimeService.hasClassAt(me.getMemberNo(), monday.withHour(10).withMinute(15), 60).hasClass()).isFalse();   // 끝나는 시각에 시작
        assertThat(freeTimeService.hasClassAt(me.getMemberNo(), monday.withHour(10).withMinute(20), 60).hasClass()).isFalse();   // 칸 반올림 없음
        assertThat(freeTimeService.hasClassAt(me.getMemberNo(), monday.withHour(10).withMinute(10), 60).hasClass()).isTrue();
        assertThat(freeTimeService.hasClassAt(me.getMemberNo(), monday.withHour(12).withMinute(0), 60).hasClass()).isFalse();    // 13:00 시작 수업 직전에 끝
        assertThat(freeTimeService.hasClassAt(me.getMemberNo(), monday.withHour(12).withMinute(5), 60).hasClass()).isTrue();
        // 모임 길이 2시간(설정값): 11:00~13:00은 13:00 수업 직전에 끝남, 11:05~13:05는 겹침
        assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), monday.withHour(11).withMinute(0)).hasClass()).isFalse();
        assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), monday.withHour(11).withMinute(5)).hasClass()).isTrue();
    }

    @Test
    void 날짜로_학기를_정하고_시간표가_없으면_경고하지_않음() throws Exception {
        Member me = student();
        addCourse(me, "SPRING", "A", time(1, "18:00", "19:00"));
        addCourse(me, "SUMMER", "계절", time(1, "18:00", "19:00"));

        FreeTimeService.ClassCheck spring = freeTimeService.hasClassAtMeeting(me.getMemberNo(), LocalDateTime.of(2027, 4, 5, 18, 0));
        assertThat(spring.hasTimetable()).isTrue();
        assertThat(spring.hasClass()).isTrue();
        assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), LocalDateTime.of(2027, 7, 12, 18, 0)).hasClass()).isTrue();    // 여름 계절학기
        assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), LocalDateTime.of(2027, 4, 6, 18, 0)).hasClass()).isFalse();    // 화요일
        FreeTimeService.ClassCheck winter = freeTimeService.hasClassAtMeeting(me.getMemberNo(), LocalDateTime.of(2027, 12, 27, 18, 0));
        assertThat(winter.hasTimetable()).isFalse();                                                                                   // 겨울 계절 시간표 없음
        assertThat(winter.hasClass()).isFalse();
    }
}
