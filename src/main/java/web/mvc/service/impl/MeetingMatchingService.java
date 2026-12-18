package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Meeting;
import web.mvc.domain.MeetingApplication;
import web.mvc.domain.MeetingMatch;
import web.mvc.domain.MeetingMatchMember;
import web.mvc.exception.MeetingException;
import web.mvc.repository.MeetingApplicationRepository;
import web.mvc.repository.MeetingMatchRepository;
import web.mvc.repository.MemberBlockRepository;
import web.mvc.util.MeetingMatcher;
import web.mvc.util.MeetingMatcher.Candidate;
import web.mvc.util.MeetingMatcher.Pair;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 매칭 실행 (U5-2, SPEC 9-4). 부르는 쪽이 모임 행을 잠근 트랜잭션 안에서만 부름 (MANDATORY)
 * 동시성: ① 모임 행 잠금(부르는 쪽) ② WAITING인 신청만 MATCHED로 바꾸는 조건부 UPDATE, 바뀐 수가 다르면 예외 → 롤백 ③ DB UNIQUE(한 주에 하나)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MeetingMatchingService {

    private final MeetingApplicationRepository applicationRepository;
    private final MeetingMatchRepository matchRepository;
    private final MemberBlockRepository blockRepository;
    private final MeetingSettings settings;
    private final MeetingNotifier notifier;
    private final web.mvc.service.DepartmentKeyService departmentKeyService;

    // 남은 사람으로 매칭이 더 이상 안 될 때까지 → 만든 매칭들
    @Transactional(propagation = Propagation.MANDATORY)
    public List<MeetingMatch> run(Meeting meeting, LocalDateTime now) {
        List<MeetingApplication> waiting = new ArrayList<>(applicationRepository.findWaitingForMatch(meeting.getMeetingId()));
        List<MeetingMatch> created = new ArrayList<>();
        if (waiting.size() < meeting.getTeamSize() * 2) return created;

        Set<Long> memberNos = new HashSet<>();
        waiting.forEach(a -> memberNos.add(a.getMember().getMemberNo()));
        Set<Pair> excluded = new HashSet<>();
        blockRepository.findPairsWithin(memberNos).forEach(r -> excluded.add(Pair.of(((Number) r[0]).longValue(), ((Number) r[1]).longValue())));
        matchRepository.findPreviousPairs(memberNos).forEach(r -> excluded.add(Pair.of(((Number) r[0]).longValue(), ((Number) r[1]).longValue())));

        boolean dept = Meeting.KIND_DEPT.equals(meeting.getKind());
        while (true) {
            Map<Long, MeetingApplication> byId = new HashMap<>();
            List<Candidate> candidates = new ArrayList<>();
            for (int i = 0; i < waiting.size(); i++) {
                MeetingApplication a = waiting.get(i);
                // 과팅: 학과 비교값으로 묶음 (U4-7). 예전 신청이라 비어 있으면 지금 계산
                String group = dept ? (a.getDepartmentKey() != null ? a.getDepartmentKey()
                        : a.getDepartment() == null ? null : departmentKeyService.keyOf(a.getSchoolId(), null, a.getDepartment()))
                        : String.valueOf(a.getSchoolId());
                if (group == null || group.isBlank()) continue;
                byId.put(a.getMeetingApplicationId(), a);
                candidates.add(new Candidate(a.getMeetingApplicationId(), a.getMember().getMemberNo(), a.getGender(), group, i));
            }
            var result = MeetingMatcher.match(candidates, meeting.getTeamSize(), excluded);
            if (result.isEmpty()) break;
            MeetingMatcher.Result r = result.get();

            LocalDateTime deadline = settings.linkDeadline(now, meeting.getMeetAt());

            MeetingMatch match = new MeetingMatch();
            match.setMeeting(meeting);
            match.setLeaderMemberNo(r.leader().memberNo());
            match.setLinkDeadline(deadline);
            // 관리자 화면용 이름 (과팅은 학과 이름, team_*_key는 30자)
            match.setTeamAKey(teamLabel(dept, byId.get(r.teamA().get(0).applicationId()), r.teamA().get(0).group()));
            match.setTeamBKey(teamLabel(dept, byId.get(r.teamB().get(0).applicationId()), r.teamB().get(0).group()));
            match.setRegDate(now);
            match.setModDate(now);
            List<Long> ids = new ArrayList<>();
            List<MeetingNotifier.Recipient> recipients = new ArrayList<>();
            for (var team : List.of(r.teamA(), r.teamB())) {
                String side = team == r.teamA() ? "A" : "B";
                for (Candidate c : team) {
                    MeetingApplication a = byId.get(c.applicationId());
                    match.getMembers().add(new MeetingMatchMember(match, a.getMember(), side));
                    ids.add(c.applicationId());
                    recipients.add(new MeetingNotifier.Recipient(a.getMember().getEmail(), c.memberNo() == r.leader().memberNo()));
                }
            }
            matchRepository.saveAndFlush(match);
            int changed = applicationRepository.markMatched(ids, match.getMeetingMatchId(), now);
            if (changed != ids.size()) {
                // 잠금 덕분에 생기면 안 되지만, 혹시 다른 처리가 먼저 바꿨으면 이번 신청 전체를 되돌림
                throw new MeetingException("신청이 몰려서 처리하지 못했어요. 잠시 후 다시 시도해 주세요.", HttpStatus.CONFLICT);
            }
            created.add(match);
            notifier.matched(recipients, meeting.getMeetAt(), deadline);
            // 같은 매칭 사람들끼리는 다음에도 다시 안 묶이게
            for (Long x : ids) for (Long y : ids) if (!x.equals(y)) excluded.add(Pair.of(byId.get(x).getMember().getMemberNo(), byId.get(y).getMember().getMemberNo()));
            waiting.removeIf(a -> ids.contains(a.getMeetingApplicationId()));
            log.info("미팅 매칭 meeting={} match={} ({}:{})", meeting.getMeetingId(), match.getMeetingMatchId(), meeting.getTeamSize(), meeting.getTeamSize());
        }
        return created;
    }

    private static String teamLabel(boolean dept, MeetingApplication a, String group) {
        String label = dept && a.getDepartment() != null ? a.getDepartment() : group;
        return label.length() <= 30 ? label : label.substring(0, 30);
    }
}
