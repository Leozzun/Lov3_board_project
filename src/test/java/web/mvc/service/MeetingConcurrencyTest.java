package web.mvc.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.service.impl.MeetingAdminServiceImpl;
import web.mvc.service.impl.MeetingServiceImpl;
import web.mvc.domain.Member;
import web.mvc.exception.MeetingException;
import web.mvc.support.MeetingFixtures;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * U5-2 동시 신청 (SPEC 9-4): 실제 스레드 여러 개가 동시에 서비스를 부름 (MockMvc 아님, 실제 MySQL jpa_test, 트랜잭션도 실제)
 * 확인하는 것: 한 사람이 두 매칭에 들어가지 않음, 한 사람이 한 주에 두 모임에 들어가지 않음, 취소와 매칭이 겹쳐도 둘 중 하나만
 */
@SpringBootTest
class MeetingConcurrencyTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime FRI = LocalDateTime.of(2026, 12, 25, 18, 0);

    @Autowired private MeetingService meetingService;
    @Autowired private MeetingFixtures fx;
    @Autowired private JdbcTemplate jdbcTemplate;
    @MockBean private EmailSender emailSender;
    @MockBean private Clock clock;

    @BeforeEach
    void setUp() {
        given(clock.getZone()).willReturn(ZONE);
        Instant wed = LocalDateTime.of(2026, 12, 16, 10, 0).atZone(ZONE).toInstant();
        given(clock.instant()).willReturn(wed);
        fx.cleanUp();
    }

    @AfterEach
    void cleanUp() {
        fx.cleanUp();
    }

    // 모든 스레드를 문 앞에 세워 두고 한꺼번에 출발
    private <T> List<Future<T>> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        for (Callable<T> t : tasks) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return t.call();
            }));
        }
        ready.await();
        go.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
        return futures;
    }

    private static String outcome(Future<?> f) {
        try {
            f.get();
            return "OK";
        } catch (Exception e) {
            return e.getCause() instanceof MeetingException ? "REJECTED" : "ERROR " + e.getCause();
        }
    }

    // 경우 1: 같은 풀(2:2)에 8명이 동시에 → 매칭 정확히 2개, 8명 모두 매칭 하나씩
    @RepeatedTest(5)
    void 같은_풀에_8명이_동시에_신청하면_매칭_2개_한_사람은_한_매칭에만() throws Exception {
        Long id = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI, null);
        List<Member> people = new ArrayList<>();
        for (int i = 0; i < 4; i++) people.add(fx.applicant("신구대학교", "MALE", "컴소과"));
        for (int i = 0; i < 4; i++) people.add(fx.applicant("신구대학교", "FEMALE", "경영과"));
        Collections.shuffle(people);
        List<Callable<Object>> tasks = new ArrayList<>();
        for (Member m : people) tasks.add(() -> meetingService.apply(m.getMemberNo(), id));
        List<String> results = runTogether(tasks).stream().map(MeetingConcurrencyTest::outcome).toList();

        assertThat(results).containsOnly("OK");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_match WHERE meeting_id = ?", Integer.class, id)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_application WHERE meeting_id = ? AND status = 'MATCHED'", Integer.class, id)).isEqualTo(8);
        // 매칭 멤버 8줄, 사람은 8명 서로 다름 (한 사람이 두 매칭에 없음)
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_match_member mm JOIN meeting_match mt ON mt.meeting_match_id = mm.meeting_match_id WHERE mt.meeting_id = ?", Integer.class, id)).isEqualTo(8);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(DISTINCT mm.member_no) FROM meeting_match_member mm JOIN meeting_match mt ON mt.meeting_match_id = mm.meeting_match_id WHERE mt.meeting_id = ?", Integer.class, id)).isEqualTo(8);
        // 신청의 매칭 번호와 매칭 멤버 표가 서로 맞음
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_application a JOIN meeting_match_member mm ON mm.meeting_match_id = a.meeting_match_id AND mm.member_no = a.member_no WHERE a.meeting_id = ?", Integer.class, id)).isEqualTo(8);
        fx.cleanUp();
    }

    // 경우 2: 한 사람이 같은 주 다른 모임 3개에 동시에 → 1개만 성공 (모임 잠금이 서로 달라도 DB UNIQUE가 막음)
    @RepeatedTest(5)
    void 한_사람이_같은_주_모임_3개에_동시에_신청하면_하나만() throws Exception {
        Long a = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI, null);
        Long b = fx.openMeeting("DEPT", 3, List.of("신구대학교"), FRI, null);
        Long c = fx.openMeeting("DEPT", 4, List.of("신구대학교"), FRI, null);
        Member m = fx.applicant("신구대학교", "MALE", "컴소과");
        List<Callable<Object>> tasks = List.of(() -> meetingService.apply(m.getMemberNo(), a), () -> meetingService.apply(m.getMemberNo(), b),
                () -> meetingService.apply(m.getMemberNo(), c));
        List<String> results = runTogether(tasks).stream().map(MeetingConcurrencyTest::outcome).toList();
        assertThat(results).filteredOn("OK"::equals).hasSize(1);
        assertThat(results).filteredOn("REJECTED"::equals).hasSize(2);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_application WHERE member_no = ? AND status IN ('WAITING','MATCHED')", Integer.class, m.getMemberNo())).isEqualTo(1);
        fx.cleanUp();
    }

    // 경우 3: 마지막 한 명이 들어와 매칭되는 순간 다른 사람이 취소 → 취소가 이기면 매칭 없음, 매칭이 이기면 취소 거부. 둘 다는 없음
    @RepeatedTest(10)
    void 취소와_매칭이_동시에_일어나도_둘_중_하나만() throws Exception {
        Long id = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI, null);
        Member m1 = fx.applicant("신구대학교", "MALE", "컴소과");
        Member m2 = fx.applicant("신구대학교", "MALE", "컴소과");
        Member f1 = fx.applicant("신구대학교", "FEMALE", "경영과");
        Member f2 = fx.applicant("신구대학교", "FEMALE", "경영과");
        meetingService.apply(m1.getMemberNo(), id);
        meetingService.apply(m2.getMemberNo(), id);
        Long f1App = meetingService.apply(f1.getMemberNo(), id).applicationId();
        List<Callable<Object>> tasks = List.of(() -> {
            meetingService.cancel(f1.getMemberNo(), f1App);
            return null;
        }, () -> meetingService.apply(f2.getMemberNo(), id));
        List<String> results = runTogether(tasks).stream().map(MeetingConcurrencyTest::outcome).toList();
        assertThat(results.get(1)).isEqualTo("OK");                              // f2 신청은 항상 성공
        Map<String, Object> f1Row = jdbcTemplate.queryForMap("SELECT status, meeting_match_id FROM meeting_application WHERE meeting_application_id = ?", f1App);
        int matches = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_match WHERE meeting_id = ?", Integer.class, id);
        if ("OK".equals(results.get(0))) {
            assertThat(f1Row.get("status")).isEqualTo("CANCELED");
            assertThat(f1Row.get("meeting_match_id")).isNull();
            assertThat(matches).isZero();
        } else {
            assertThat(results.get(0)).isEqualTo("REJECTED");
            assertThat(f1Row.get("status")).isEqualTo("MATCHED");
            assertThat(matches).isEqualTo(1);
        }
        fx.cleanUp();
    }

    // 경우 4: 3:3 풀에 남 6명(과 2개)·여 6명(과 2개)이 동시에 → 매칭 2개, 각 매칭은 과 대 과
    @Test
    void 삼대삼_12명_동시_신청도_과_대_과로_2개() throws Exception {
        Long id = fx.openMeeting("DEPT", 3, List.of("신구대학교"), FRI, null);
        List<Member> people = new ArrayList<>();
        for (String[] s : new String[][]{{"MALE", "컴소과"}, {"MALE", "기계과"}, {"FEMALE", "경영과"}, {"FEMALE", "간호과"}}) {
            for (int i = 0; i < 3; i++) people.add(fx.applicant("신구대학교", s[0], s[1]));
        }
        Collections.shuffle(people);
        List<Callable<Object>> tasks = new ArrayList<>();
        for (Member m : people) tasks.add(() -> meetingService.apply(m.getMemberNo(), id));
        assertThat(runTogether(tasks).stream().map(MeetingConcurrencyTest::outcome).toList()).containsOnly("OK");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_match WHERE meeting_id = ?", Integer.class, id)).isEqualTo(2);
        // 각 매칭의 팀 안에서 학과가 하나뿐
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM (SELECT mm.meeting_match_id, mm.team, COUNT(DISTINCT m.department) d FROM meeting_match_member mm "
                + "JOIN member m ON m.member_no = mm.member_no JOIN meeting_match mt ON mt.meeting_match_id = mm.meeting_match_id WHERE mt.meeting_id = ? "
                + "GROUP BY mm.meeting_match_id, mm.team HAVING d > 1) t", Integer.class, id)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(DISTINCT mm.member_no) FROM meeting_match_member mm JOIN meeting_match mt ON mt.meeting_match_id = mm.meeting_match_id WHERE mt.meeting_id = ?", Integer.class, id)).isEqualTo(12);
    }

    // READ COMMITTED는 잠금을 잡는 메서드에만: 신청·취소·관리자 취소·관리자 삭제(U5-3 보완) (클래스 전체는 기본 격리 수준)
    @Test
    void 격리_수준은_신청_취소_관리자_취소_메서드에만() throws Exception {
        assertThat(MeetingServiceImpl.class.getAnnotation(Transactional.class).isolation()).isEqualTo(Isolation.DEFAULT);
        assertThat(MeetingAdminServiceImpl.class.getAnnotation(Transactional.class).isolation()).isEqualTo(Isolation.DEFAULT);
        assertThat(MeetingServiceImpl.class.getMethod("apply", Long.class, Long.class).getAnnotation(Transactional.class).isolation()).isEqualTo(Isolation.READ_COMMITTED);
        assertThat(MeetingServiceImpl.class.getMethod("cancel", Long.class, Long.class).getAnnotation(Transactional.class).isolation()).isEqualTo(Isolation.READ_COMMITTED);
        assertThat(MeetingAdminServiceImpl.class.getMethod("cancel", Long.class).getAnnotation(Transactional.class).isolation()).isEqualTo(Isolation.READ_COMMITTED);
        assertThat(MeetingAdminServiceImpl.class.getMethod("delete", Long.class).getAnnotation(Transactional.class).isolation()).isEqualTo(Isolation.READ_COMMITTED);
        long others = java.util.Arrays.stream(MeetingServiceImpl.class.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(Transactional.class) && m.getAnnotation(Transactional.class).isolation() == Isolation.READ_COMMITTED).count()
                + java.util.Arrays.stream(MeetingAdminServiceImpl.class.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(Transactional.class) && m.getAnnotation(Transactional.class).isolation() == Isolation.READ_COMMITTED).count();
        assertThat(others).isEqualTo(4);
    }
}
