package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Meeting;
import web.mvc.domain.Member;
import web.mvc.dto.meeting.MeetingListResDto;
import web.mvc.dto.meeting.MeetingResDto;
import web.mvc.exception.MeetingException;
import web.mvc.exception.MemberException;
import web.mvc.repository.MeetingRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.service.MeetingService;
import web.mvc.service.SchoolVerificationService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

// 사용자 미팅 (U5-1): 학교 인증 회원에게 우리 학교가 들어간 모집 중 모임만
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MeetingServiceImpl implements MeetingService {

    private final MeetingRepository meetingRepository;
    private final MemberRepository memberRepository;
    private final SchoolVerificationService schoolVerificationService;
    private final Clock clock;

    @Override
    public MeetingListResDto getOpenMeetings(Long memberNo, String kind) {
        String k = kind == null || kind.isBlank() ? Meeting.KIND_DEPT : kind;
        if (!Meeting.KINDS.contains(k)) throw new MeetingException("종류는 과팅(DEPT) 또는 학팅(SCHOOL)이에요.");
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원 번호 없음"));
        schoolVerificationService.requireSchoolVerified(member);
        LocalDateTime now = LocalDateTime.now(clock);
        if (member.getSchool() == null) return new MeetingListResDto(now, List.of());      // 관리자(학교 없음)
        return new MeetingListResDto(now, meetingRepository.findOpenBySchool(member.getSchool().getSchoolId(), k).stream().map(MeetingResDto::new).toList());
    }
}
