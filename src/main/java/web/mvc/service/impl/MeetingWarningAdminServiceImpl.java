package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Meeting;
import web.mvc.domain.MeetingMatch;
import web.mvc.domain.MeetingMatchAccessLog;
import web.mvc.domain.MeetingMatchMember;
import web.mvc.domain.MeetingWarning;
import web.mvc.domain.Member;
import web.mvc.dto.meeting.MatchAccessLogResDto;
import web.mvc.dto.meeting.MeetingWarningAdminResDto;
import web.mvc.dto.meeting.NoShowDetailResDto;
import web.mvc.dto.meeting.NoShowSummaryResDto;
import web.mvc.exception.MeetingException;
import web.mvc.repository.MeetingMatchAccessLogRepository;
import web.mvc.repository.MeetingMatchRepository;
import web.mvc.repository.MeetingNoShowReportRepository;
import web.mvc.repository.MeetingWarningRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.service.MeetingWarningAdminService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 관리자 미팅 경고·노쇼 (U5-4)
 * - 경고 목록·잘못된 경고 취소. 제한은 저장하지 않고 볼 때마다 계산(MeetingWarningService) → 취소하면 바로 풀림
 * - 운영 관리자는 평소 숫자만(SPEC 9-5-2). 노쇼 신고가 들어온 매칭 하나만 열어 볼 수 있고, 열 때마다 열람 기록을 남김
 *   열어 볼 때도 오픈채팅 링크·카페 같은 미팅 내용은 주지 않음 (참가자·신고·경고만)
 */
@Service
@Transactional
@RequiredArgsConstructor
public class MeetingWarningAdminServiceImpl implements MeetingWarningAdminService {

    private static final int LIST_SIZE = 300;

    private final MeetingWarningRepository warningRepository;
    private final MeetingNoShowReportRepository noShowRepository;
    private final MeetingMatchAccessLogRepository accessLogRepository;
    private final MeetingMatchRepository matchRepository;
    private final MemberRepository memberRepository;
    private final MeetingWarningService warningService;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<MeetingWarningAdminResDto> getWarnings(Long memberNo) {
        return toDtos(warningRepository.findForAdmin(memberNo, PageRequest.of(0, LIST_SIZE)));
    }

    @Override
    public MeetingWarningAdminResDto cancelWarning(Long warningId) {
        if (!warningRepository.existsById(warningId)) throw new MeetingException("없는 경고예요.", HttpStatus.NOT_FOUND);
        if (warningRepository.cancel(warningId, LocalDateTime.now(clock)) != 1) {
            throw new MeetingException("이미 취소된 경고예요.", HttpStatus.CONFLICT);
        }
        return toDtos(List.of(warningRepository.findById(warningId).orElseThrow())).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoShowSummaryResDto> getNoShowMatches() {
        List<NoShowSummaryResDto> out = new ArrayList<>();
        for (Object[] r : noShowRepository.summarizeByMatch()) {
            Long matchId = (Long) r[0];
            MeetingMatch match = matchRepository.findById(matchId).orElse(null);
            if (match == null) continue;
            Meeting m = match.getMeeting();
            boolean confirmed = warningRepository.existsByMatchAndReason(matchId, MeetingWarning.REASON_NO_SHOW);
            out.add(new NoShowSummaryResDto(matchId, m.getMeetingId(), m.getKind(), m.getTeamSize(), m.getMeetAt(),
                    (Long) r[1], (Long) r[2], (Long) r[3], confirmed, (LocalDateTime) r[4]));
        }
        return out;
    }

    @Override
    public NoShowDetailResDto openNoShowMatch(Long adminNo, Long matchId) {
        // 신고가 들어온 매칭만 (평소 매칭 내용은 열람 불가)
        if (!noShowRepository.existsByMeetingMatchId(matchId)) {
            throw new MeetingException("노쇼 신고가 들어온 매칭만 열어 볼 수 있어요.", HttpStatus.FORBIDDEN);
        }
        MeetingMatch match = matchRepository.findWithMembers(matchId).orElseThrow(() -> new MeetingException("없는 매칭이에요.", HttpStatus.NOT_FOUND));
        accessLogRepository.save(new MeetingMatchAccessLog(adminNo, matchId, LocalDateTime.now(clock)));
        Meeting m = match.getMeeting();
        List<NoShowDetailResDto.Person> people = new ArrayList<>();
        for (MeetingMatchMember mm : match.getMembers()) {
            Member x = mm.getMember();
            people.add(new NoShowDetailResDto.Person(x.getMemberNo(), x.getId(), x.getName(), mm.getTeam(), x.getMemberNo().equals(match.getLeaderMemberNo())));
        }
        List<NoShowDetailResDto.Report> reports = noShowRepository.findByMeetingMatchIdOrderByRegDate(matchId).stream()
                .map(r -> new NoShowDetailResDto.Report(r.getReporterMemberNo(), r.getTargetMemberNo(), r.getRegDate())).toList();
        return new NoShowDetailResDto(matchId, m.getMeetingId(), m.getKind(), m.getTeamSize(), m.getMeetAt(), match.getStatus(),
                people, reports, toDtos(warningRepository.findByMeetingMatchIdOrderByRegDate(matchId)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatchAccessLogResDto> getAccessLogs() {
        return accessLogRepository.findTop200ByOrderByRegDateDesc().stream()
                .map(l -> new MatchAccessLogResDto(l.getMeetingMatchAccessLogId(), l.getAdminMemberNo(), l.getMeetingMatchId(), l.getRegDate())).toList();
    }

    private List<MeetingWarningAdminResDto> toDtos(List<MeetingWarning> ws) {
        LocalDateTime now = LocalDateTime.now(clock);
        Set<Long> nos = ws.stream().map(MeetingWarning::getMemberNo).collect(Collectors.toSet());
        Map<Long, Member> members = memberRepository.findAllById(nos).stream().collect(Collectors.toMap(Member::getMemberNo, x -> x));
        Map<Long, MeetingWarningService.Restriction> restrictions = new HashMap<>();
        for (Long no : nos) restrictions.put(no, warningService.restriction(no, now));
        return ws.stream().map(w -> {
            Member x = members.get(w.getMemberNo());
            MeetingWarningService.Restriction r = restrictions.get(w.getMemberNo());
            return new MeetingWarningAdminResDto(w.getMeetingWarningId(), w.getMemberNo(), x == null ? null : x.getId(), x == null ? null : x.getName(),
                    w.getReason(), w.getCount(), w.getMeetingMatchId(), w.getRegDate(), w.getCanceledDate(), r.total(), r.until());
        }).toList();
    }
}
