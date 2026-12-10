package web.mvc.support;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import web.mvc.domain.Member;
import web.mvc.dto.meeting.MeetingReqDto;
import web.mvc.repository.MemberRepository;
import web.mvc.service.MeetingAdminService;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 미팅 테스트 준비 (U5-2): 모집 중 모임, 신청 조건을 다 갖춘 회원(학교 인증·만 19세 이상·성별·학과·대표 사진)
 * 정리: cleanUp() → 모임 전부(신청·매칭은 같이 지워짐) → 회원
 */
@Component
@RequiredArgsConstructor
public class MeetingFixtures {

    private final TestMembers testMembers;
    private final MemberRepository memberRepository;
    private final MeetingAdminService meetingAdminService;
    private final JdbcTemplate jdbcTemplate;

    public Long schoolId(String name) {
        return jdbcTemplate.queryForObject("SELECT school_id FROM school WHERE school_name = ?", Long.class, name);
    }

    // 모집 중 모임 (승인까지)
    public Long openMeeting(String kind, int teamSize, List<String> schools, LocalDateTime meetAt, Integer genderCap) {
        MeetingReqDto dto = new MeetingReqDto();
        dto.setKind(kind);
        dto.setTeamSize(teamSize);
        dto.setSchoolIds(schools.stream().map(this::schoolId).toList());
        dto.setMeetAt(meetAt);
        dto.setGenderCap(genderCap);
        Long id = meetingAdminService.create(null, dto).getMeetingId();
        meetingAdminService.open(id);
        return id;
    }

    public Member applicant(String school, String gender, String department) {
        Member m = testMembers.verifySchool(testMembers.create("ROLE_USER"), school);
        m.setGender(gender);
        m.setDepartment(department);
        m = memberRepository.save(m);
        jdbcTemplate.update("INSERT INTO member_photo (member_no, image_key, sort_order, reg_date) VALUES (?, 'test/meeting.jpg', 0, NOW(6))", m.getMemberNo());
        return m;
    }

    public void cleanUp() {
        jdbcTemplate.update("DELETE FROM meeting_warning");
        jdbcTemplate.update("DELETE FROM meeting_match_access_log");
        jdbcTemplate.update("DELETE FROM meeting");
        jdbcTemplate.update("UPDATE school SET google_place_id = NULL");
        jdbcTemplate.update("UPDATE school SET meeting_enabled = 0");
        testMembers.cleanUp();
    }
}
