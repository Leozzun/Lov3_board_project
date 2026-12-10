package web.mvc.dev;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.MeetingApplication;
import web.mvc.domain.MeetingMatch;
import web.mvc.domain.Member;
import web.mvc.domain.MemberPhoto;
import web.mvc.domain.School;
import web.mvc.exception.MeetingException;
import web.mvc.jwt.JWTUtil;
import web.mvc.repository.MeetingApplicationRepository;
import web.mvc.repository.MeetingMatchRepository;
import web.mvc.repository.MemberPhotoRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.SchoolRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * dev 전용: 로컬 확인용 테스트 회원 만들기·지우기·그 계정으로 보기, 모임별 신청 목록·매칭 결과 (U5-2)
 * - 아이디가 devtest_로 시작하는 계정만 다룸. 학교 인증·생년월일(2000-01-01)·대표 사진(파일 없는 자리 표시 키)까지 갖춤
 * - 비밀번호는 아무도 모르는 임의 값 → 로그인은 관리자 화면 "이 계정으로 보기"(토큰 발급)로만
 * - 운영(prod)에서는 빈이 없고(@Profile), 메서드마다 DevToolsGuard로 한 번 더 막음
 */
@Service
@Profile("dev")
@Transactional
@RequiredArgsConstructor
public class DevTestMemberService {

    public static final String ID_PREFIX = "devtest_";
    public static final String PHOTO_KEY = "dev-test/placeholder.jpg";
    private static final int MAX_PER_REQUEST = 50;

    private final DevToolsGuard guard;
    private final MemberRepository memberRepository;
    private final MemberPhotoRepository photoRepository;
    private final SchoolRepository schoolRepository;
    private final MeetingApplicationRepository applicationRepository;
    private final MeetingMatchRepository matchRepository;
    private final PasswordEncoder passwordEncoder;
    private final JWTUtil jwtUtil;
    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;
    private final web.mvc.service.MeetingMatchService matchService;

    public record GroupReq(String school, String department, String gender, Integer count) {
    }

    // applicationStatus: 가장 최근 신청의 상태(WAITING·MATCHED·CANCELED·EXPIRED), 신청이 없으면 null. dev 화면에서 계정마다 지금 상태 표시용
    public record TestMember(Long memberNo, String id, String name, String gender, String department, String schoolName,
                             Long meetingId, String applicationStatus, Long matchId) {
        static TestMember of(Member m) {
            return of(m, null);
        }

        static TestMember of(Member m, Map<String, Object> app) {
            return new TestMember(m.getMemberNo(), m.getId(), m.getName(), m.getGender(), m.getDepartment(), m.getSchool() == null ? null : m.getSchool().getSchoolName(),
                    app == null ? null : ((Number) app.get("meeting_id")).longValue(),
                    app == null ? null : (String) app.get("status"),
                    app == null || app.get("meeting_match_id") == null ? null : ((Number) app.get("meeting_match_id")).longValue());
        }
    }

    public List<TestMember> create(List<GroupReq> groups) {
        guard.require();
        if (groups == null || groups.isEmpty()) throw new MeetingException("만들 계정을 넣어 주세요.");
        int total = groups.stream().mapToInt(g -> g.count() == null ? 0 : g.count()).sum();
        if (total < 1 || total > MAX_PER_REQUEST) throw new MeetingException("한 번에 1~" + MAX_PER_REQUEST + "명까지 만들 수 있어요.");
        LocalDateTime now = LocalDateTime.now(clock);
        List<TestMember> created = new ArrayList<>();
        for (GroupReq g : groups) {
            School school = schoolRepository.findBySchoolName(g.school() == null ? "" : g.school().strip())
                    .orElseThrow(() -> new MeetingException("없는 학교예요: " + g.school(), HttpStatus.NOT_FOUND));
            if (!"MALE".equals(g.gender()) && !"FEMALE".equals(g.gender())) throw new MeetingException("성별은 MALE 또는 FEMALE이에요.");
            String dept = g.department() == null || g.department().isBlank() ? null : g.department().strip();
            String domain = school.getDomains().isEmpty() ? "dev.test" : school.getDomains().get(0).getDomain();
            for (int i = 0; i < (g.count() == null ? 0 : g.count()); i++) {
                String r = UUID.randomUUID().toString().replace("-", "");
                Member m = new Member();
                m.setId(ID_PREFIX + r.substring(0, 8));
                m.setPwd(passwordEncoder.encode(UUID.randomUUID().toString()));
                m.setName(uniqueName());
                m.setEmail("devtest-" + r.substring(0, 10) + "@" + domain);
                m.setGender(g.gender());
                m.setBirthDate(LocalDate.of(2000, 1, 1));
                m.setDepartment(dept);
                m.setRole("ROLE_USER");
                m.setSchool(school);
                m.setSchoolVerifiedDate(now);
                m.setSchoolEmailHash(r + UUID.randomUUID().toString().replace("-", ""));
                m.setRegDate(now);
                memberRepository.save(m);
                MemberPhoto p = new MemberPhoto();
                p.setMember(m);
                p.setImageKey(PHOTO_KEY);
                p.setSortOrder(0);
                p.setRegDate(now);
                photoRepository.save(p);
                created.add(TestMember.of(m));
            }
        }
        return created;
    }

    @Transactional(readOnly = true)
    public List<TestMember> list() {
        guard.require();
        List<Member> members = memberRepository.findAll().stream().filter(m -> m.getId() != null && m.getId().startsWith(ID_PREFIX)).toList();
        Map<Long, Map<String, Object>> latest = new HashMap<>();
        if (!members.isEmpty()) {
            String in = String.join(",", members.stream().map(m -> String.valueOf(m.getMemberNo())).toList());
            for (Map<String, Object> row : jdbcTemplate.queryForList("SELECT member_no, meeting_id, status, meeting_match_id FROM meeting_application "
                    + "WHERE member_no IN (" + in + ") ORDER BY apply_date DESC, meeting_application_id DESC")) {
                latest.putIfAbsent(((Number) row.get("member_no")).longValue(), row);
            }
        }
        return members.stream().sorted(java.util.Comparator.comparing(Member::getMemberNo)).map(m -> TestMember.of(m, latest.get(m.getMemberNo()))).toList();
    }

    // 테스트 계정과 그 계정이 들어간 매칭·신청·사진·차단을 모두 지움 → 지운 계정 수
    public int deleteAll() {
        guard.require();
        List<Long> ids = jdbcTemplate.queryForList("SELECT member_no FROM member WHERE id LIKE 'devtest\\_%'", Long.class);
        if (ids.isEmpty()) return 0;
        String in = String.join(",", ids.stream().map(String::valueOf).toList());
        jdbcTemplate.update("DELETE FROM meeting_match WHERE meeting_match_id IN (SELECT meeting_match_id FROM (SELECT DISTINCT meeting_match_id FROM meeting_match_member WHERE member_no IN (" + in + ")) t)");
        jdbcTemplate.update("DELETE FROM meeting_match WHERE leader_member_no IN (" + in + ")");
        jdbcTemplate.update("DELETE FROM meeting_application WHERE member_no IN (" + in + ")");
        jdbcTemplate.update("DELETE FROM meeting_warning WHERE member_no IN (" + in + ")");
        jdbcTemplate.update("DELETE FROM member_photo WHERE member_no IN (" + in + ")");
        jdbcTemplate.update("DELETE FROM member_agreement WHERE member_no IN (" + in + ")");
        try {
            return jdbcTemplate.update("DELETE FROM member WHERE member_no IN (" + in + ")");
        } catch (RuntimeException e) {
            throw new MeetingException("글·댓글 등을 남긴 테스트 계정이 있어서 한 번에 지우지 못했어요. 그 글을 먼저 지워 주세요.", HttpStatus.CONFLICT);
        }
    }

    // 관리자 화면 "이 계정으로 보기": 테스트 계정 토큰 (1시간). 로그인 응답과 같은 회원 정보
    @Transactional(readOnly = true)
    public Map<String, Object> token(Long memberNo) {
        guard.require();
        Member m = memberRepository.findById(memberNo).filter(x -> x.getId().startsWith(ID_PREFIX))
                .orElseThrow(() -> new MeetingException("테스트 계정이 아니에요.", HttpStatus.NOT_FOUND));
        Map<String, Object> member = new HashMap<>();
        member.put("memberNo", m.getMemberNo());
        member.put("id", m.getId());
        member.put("name", m.getName());
        member.put("role", m.getRole());
        member.put("onboardingSteps", m.getOnboardingSteps());
        member.put("schoolVerified", m.isSchoolVerified());
        member.put("schoolName", m.getSchool() == null ? null : m.getSchool().getSchoolName());
        return Map.of("token", jwtUtil.createJwt(m, m.getRole(), 1000L * 60 * 60), "member", member);
    }

    public record DevApplication(Long applicationId, Long memberNo, String name, String gender, String department, Long schoolId,
                                 String status, String cancelReason, LocalDateTime applyDate, Long matchId) {
    }

    public record DevMatch(Long matchId, String status, Long leaderMemberNo, LocalDateTime linkDeadline, String teamAKey, String teamBKey,
                           List<String> teamA, List<String> teamB) {
    }

    public record DevMeetingDetail(List<DevApplication> applications, List<DevMatch> matches) {
    }

    // 모임별 개인 신청 목록·매칭 결과 (dev에서만. 운영 관리자는 숫자만)
    @Transactional(readOnly = true)
    public DevMeetingDetail meetingDetail(Long meetingId) {
        guard.require();
        List<DevApplication> apps = applicationRepository.findAllForDev(meetingId).stream().map((MeetingApplication a) -> new DevApplication(
                a.getMeetingApplicationId(), a.getMember().getMemberNo(), a.getMember().getName(), a.getGender(), a.getDepartment(), a.getSchoolId(),
                a.getStatus(), a.getCancelReason(), a.getApplyDate(), a.getMeetingMatchId())).toList();
        List<DevMatch> matches = matchRepository.findByMeetingWithMembers(meetingId).stream().map((MeetingMatch mt) -> new DevMatch(
                mt.getMeetingMatchId(), mt.getStatus(), mt.getLeaderMemberNo(), mt.getLinkDeadline(), mt.getTeamAKey(), mt.getTeamBKey(),
                mt.getMembers().stream().filter(x -> "A".equals(x.getTeam())).map(x -> x.getMember().getName()).toList(),
                mt.getMembers().stream().filter(x -> "B".equals(x.getTeam())).map(x -> x.getMember().getName()).toList())).toList();
        return new DevMeetingDetail(apps, matches);
    }

    // dev: 이 매칭의 링크 마감을 지금으로 당기고 바로 마감 처리 (취소·경고·풀 복귀 흐름 확인용, U5-3)
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public boolean expireLinkNow(Long matchId) {
        guard.require();
        int n = jdbcTemplate.update("UPDATE meeting_match SET link_deadline = ? WHERE meeting_match_id = ? AND status = 'PENDING_LINK'",
                LocalDateTime.now(clock).minusSeconds(1), matchId);
        if (n == 0) throw new MeetingException("링크를 기다리는 매칭이 아니에요.", HttpStatus.CONFLICT);
        return matchService.expireLink(matchId);
    }

    // dev: 모임 시각 당기기 (U5-4). LATE_CANCEL = 지금 + 12시간(늦은 취소 경고 확인), REPORT_OPEN = 1시간 전(노쇼 신고 가능),
    // REPORT_CLOSED = 25시간 전(신고 마감). 끝 시각은 + 2시간, 모집 마감은 기존 값과 (미팅 - 48시간) 중 이른 쪽. 노쇼 신고는 링크가 올라간(확정) 매칭만
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public Map<String, Object> shiftMeetingTime(Long meetingId, String mode) {
        guard.require();
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);
        LocalDateTime meetAt = switch (mode == null ? "" : mode) {
            case "LATE_CANCEL" -> now.plusHours(12);
            case "REPORT_OPEN" -> now.minusHours(1);
            case "REPORT_CLOSED" -> now.minusHours(25);
            default -> throw new MeetingException("mode는 LATE_CANCEL, REPORT_OPEN, REPORT_CLOSED 중 하나예요.");
        };
        int n = jdbcTemplate.update("UPDATE meeting SET meet_at = ?, end_at = ?, apply_end = LEAST(apply_end, ?), mod_date = ? WHERE meeting_id = ?",
                meetAt, meetAt.plusHours(2), meetAt.minusHours(48), now, meetingId);
        if (n == 0) throw new MeetingException("없는 모임이에요.", HttpStatus.NOT_FOUND);
        return Map.of("meetingId", meetingId, "meetAt", meetAt.toString());
    }

    private String uniqueName() {
        for (int i = 0; i < 20; i++) {
            String name = "테스트" + (1000 + (int) (Math.random() * 9000));
            if (!memberRepository.existsByName(name)) return name;
        }
        return "테스트" + UUID.randomUUID().toString().substring(0, 6);
    }
}
