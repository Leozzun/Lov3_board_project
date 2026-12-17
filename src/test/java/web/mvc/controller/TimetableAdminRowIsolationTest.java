package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.domain.Member;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.repository.TimetableCourseTimeRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.service.FreeTimeService;
import web.mvc.support.TestMembers;
import web.mvc.util.SemesterCalendar;

import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// V44: 관리자가 등록한 학과 시간표(member_no NULL)가 회원 시간표를 쓰는 곳에 섞이지 않는지
@SpringBootTest
@AutoConfigureMockMvc
class TimetableAdminRowIsolationTest {

    private static final String ADMIN_COURSE = "관리자등록과목";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private FreeTimeService freeTimeService;
    @Autowired private TimetableSemesterRepository semesterRepository;
    @Autowired private TimetableCourseRepository courseRepository;
    @Autowired private TimetableCourseTimeRepository courseTimeRepository;

    private final List<Long> adminRows = new ArrayList<>();
    private Member me;
    private LocalDate today;
    private SemesterCalendar.YearTerm now;
    private long adminCourseId;

    @BeforeEach
    void setUp() {
        me = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        now = freeTimeService.termOf(today);
        // 내 학교·이번 학기, 매일 09:00~22:00 수업인 관리자 시간표
        long semesterId = adminRow(now.year(), now.term(), "격리 테스트 A반");
        jdbcTemplate.update("INSERT INTO timetable_course (timetable_semester_id, name, credit, major, grade, exclude_from_gpa, color_index, source, reg_date, mod_date) "
                + "VALUES (?, ?, 3.0, 1, 'A+', 0, 0, 'MANUAL', NOW(6), NOW(6))", semesterId, ADMIN_COURSE);
        adminCourseId = jdbcTemplate.queryForObject("SELECT timetable_course_id FROM timetable_course WHERE timetable_semester_id = ?", Long.class, semesterId);
        for (int day = 1; day <= 7; day++) {
            jdbcTemplate.update("INSERT INTO timetable_course_time (timetable_course_id, day_of_week, start_time, end_time) VALUES (?, ?, '09:00', '22:00')", adminCourseId, day);
        }
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", me.getMemberNo());
        for (Long id : adminRows) jdbcTemplate.update("DELETE FROM timetable_semester WHERE timetable_semester_id = ?", id);
        adminRows.clear();
        testMembers.cleanUp();
    }

    private long adminRow(int year, String term, String title) {
        jdbcTemplate.update("INSERT INTO timetable_semester (member_no, year, term, reg_date, share_school_id, share_department, share_department_key, share_title) "
                + "VALUES (NULL, ?, ?, NOW(6), ?, '격리테스트과', '격리테스트', ?)", year, term, me.getSchool().getSchoolId(), title);
        Long id = jdbcTemplate.queryForObject("SELECT MAX(timetable_semester_id) FROM timetable_semester WHERE member_no IS NULL AND share_title = ?", Long.class, title);
        adminRows.add(id);
        return id;
    }

    private JsonNode json(String path) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get(path).header("Authorization", testMembers.bearer(me)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));   // 한글 비교용
    }

    @Test
    void 시간표가_없는_회원에게_관리자_시간표가_보이지_않음() throws Exception {
        String path = "/timetables/" + now.year() + "/" + now.term();
        assertThat(json("/timetables").get("semesters")).isEmpty();
        assertThat(json(path).get("courses")).isEmpty();
        assertThat(json(path + "/free").get("hasTimetable").asBoolean()).isFalse();
        assertThat(json("/grades").toString()).doesNotContain(ADMIN_COURSE);
        assertThat(json("/home").toString()).contains("weekCourses").doesNotContain(ADMIN_COURSE);

        // 미팅 수업 겹침: 관리자 시간표는 매일 수업이지만 내 시간표가 없으므로 "없음"
        LocalDateTime noon = today.atTime(12, 0);
        assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), noon)).isEqualTo(new FreeTimeService.ClassCheck(false, false));
        assertThat(freeTimeService.classAtMeetings(me.getMemberNo(), List.of(noon)).get(noon)).isNull();
    }

    @Test
    void 내_시간표가_있어도_섞이지_않음() throws Exception {
        String path = "/timetables/" + now.year() + "/" + now.term();
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        mockMvc.perform(post(path + "/courses").header("Authorization", testMembers.bearer(me)).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "내과목", "times", List.of(Map.of("dayOfWeek", 1, "startTime", "09:00", "endTime", "10:00"))))))
                .andExpect(status().isCreated());

        assertThat(json("/timetables").get("semesters")).hasSize(1);
        assertThat(json("/timetables").get("semesters").get(0).get("courseCount").asInt()).isEqualTo(1);
        assertThat(json(path).get("courses")).hasSize(1);
        assertThat(json(path).get("courses").get(0).get("overlapWith")).isEmpty();
        assertThat(json("/grades").toString()).contains("내과목").doesNotContain(ADMIN_COURSE);
        assertThat(json("/home").toString()).contains("내과목").doesNotContain(ADMIN_COURSE);
        if (freeTimeService.termOf(monday).equals(now)) {
            assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), monday.atTime(15, 0))).isEqualTo(new FreeTimeService.ClassCheck(true, false));
        }
    }

    @Test
    void 관리자_과목은_회원이_고치거나_지울_수_없음_404() throws Exception {
        String auth = testMembers.bearer(me);
        mockMvc.perform(put("/timetables/courses/" + adminCourseId).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"바꿈\",\"times\":[]}")).andExpect(status().isNotFound());
        mockMvc.perform(put("/timetables/courses/" + adminCourseId + "/grade").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"grade\":\"F\"}")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/timetables/courses/" + adminCourseId).header("Authorization", auth)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/timetables/" + now.year() + "/" + now.term()).header("Authorization", auth)).andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("SELECT name FROM timetable_course WHERE timetable_course_id = ?", String.class, adminCourseId)).isEqualTo(ADMIN_COURSE);
    }

    @Test
    void 회원이_탈퇴해도_관리자_시간표는_남음() throws Exception {
        mockMvc.perform(post("/members/my/withdraw").header("Authorization", testMembers.bearer(me)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"pwd\":\"abcd1234\"}")).andExpect(status().isNoContent());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_course WHERE timetable_course_id = ?", Integer.class, adminCourseId)).isEqualTo(1);
    }

    @Test
    void 회원_번호가_null이어도_관리자_시간표를_찾지_않음() {
        assertThat(semesterRepository.findByMemberNoAndYearAndTerm(null, now.year(), now.term())).isEmpty();
        assertThat(semesterRepository.existsByMemberNoAndYearAndTerm(null, now.year(), now.term())).isFalse();
        assertThat(semesterRepository.findWithCourseCount(null)).isEmpty();
        assertThat(courseRepository.findMine(adminCourseId, null)).isEmpty();
        assertThat(courseRepository.findAllOfMember(null)).isEmpty();
        assertThat(courseTimeRepository.findBusySlots(null, now.year(), now.term())).isEmpty();
    }

    @Test
    void DB가_잘못된_행과_같은_제목을_막음() {
        // 회원 번호도 제목도 없음 / 회원 행에 제목 → CHECK
        assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO timetable_semester (member_no, year, term, reg_date) VALUES (NULL, 2027, 'SPRING', NOW(6))"))
                .isInstanceOfAny(DataIntegrityViolationException.class, UncategorizedSQLException.class).hasMessageContaining("chk_timetable_semester_owner");
        assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO timetable_semester (member_no, year, term, reg_date, share_title) VALUES (?, 2027, 'SPRING', NOW(6), '제목')", me.getMemberNo()))
                .isInstanceOfAny(DataIntegrityViolationException.class, UncategorizedSQLException.class).hasMessageContaining("chk_timetable_semester_owner");
        adminRow(now.year(), now.term(), "격리 테스트 B반");                                         // 제목이 다르면 여러 개 가능
        assertThatThrownBy(() -> adminRow(now.year(), now.term(), "격리 테스트 A반"))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("uk_timetable_semester_admin");
    }
}
