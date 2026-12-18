package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Meeting;
import web.mvc.domain.MeetingApplication;
import web.mvc.domain.MeetingMatch;
import web.mvc.domain.MeetingMatchMember;
import web.mvc.domain.Member;
import web.mvc.domain.MemberBlock;
import web.mvc.domain.School;
import web.mvc.dto.meeting.ApplyResDto;
import web.mvc.dto.meeting.BlockResDto;
import web.mvc.dto.meeting.MatchResDto;
import web.mvc.dto.meeting.MeetingListResDto;
import web.mvc.dto.meeting.OpenMeetingResDto;
import web.mvc.dto.meeting.MeetingRestrictionResDto;
import web.mvc.dto.meeting.MeetingResDto;
import web.mvc.dto.meeting.MeetingStatsResDto;
import web.mvc.dto.meeting.MyMeetingResDto;
import web.mvc.dto.member.MemberProfileResDto;
import web.mvc.exception.MeetingException;
import web.mvc.exception.MemberException;
import web.mvc.repository.MeetingApplicationRepository;
import web.mvc.repository.MeetingMatchRepository;
import web.mvc.repository.MeetingRepository;
import web.mvc.repository.MemberBlockRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.SchoolRepository;
import web.mvc.service.FreeTimeService;
import web.mvc.service.MeetingService;
import web.mvc.service.S3FileService;
import web.mvc.service.SchoolVerificationService;
import web.mvc.util.AgeUtil;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 사용자 미팅 (U5-1·U5-2, SPEC 9-3·9-4)
 * 신청·취소는 모임 행을 잠그고(FOR UPDATE) 처리 → 같은 풀은 차례로, 다른 풀은 동시에. 매칭은 신청할 때마다 바로
 * 잠금은 트랜잭션의 맨 처음에, 격리 수준은 READ COMMITTED:
 *   MySQL 기본(REPEATABLE READ)은 첫 일반 조회 때 스냅숏을 고정하므로, 잠금을 기다리기 전에 조회를 하면
 *   잠금을 얻은 뒤에도 앞사람이 커밋한 신청·매칭이 안 보여 오래된 대기 목록으로 매칭하게 됨 (동시 신청 테스트에서 확인, 2026-12-10)
 */
@Service
@Transactional
@RequiredArgsConstructor
public class MeetingServiceImpl implements MeetingService {

    private static final int MIN_AGE = 19;
    private static final int GROUP_SHOW_MIN = 3;       // 3명 이상인 과·학교만 이름 표시

    private final MeetingRepository meetingRepository;
    private final MeetingApplicationRepository applicationRepository;
    private final MeetingMatchRepository matchRepository;
    private final MemberBlockRepository blockRepository;
    private final MemberRepository memberRepository;
    private final SchoolRepository schoolRepository;
    private final SchoolVerificationService schoolVerificationService;
    private final FreeTimeService freeTimeService;
    private final MeetingMatchingService matchingService;
    private final MeetingSettings settings;
    private final MeetingWarningService warningService;
    private final web.mvc.repository.MeetingNoShowReportRepository noShowRepository;
    private final S3FileService s3FileService;
    private final MeetingCafeService cafeService;
    private final Clock clock;
    private final web.mvc.service.DepartmentKeyService departmentKeyService;

    @Override
    @Transactional(readOnly = true)
    public MeetingListResDto getOpenMeetings(Long memberNo, String kind) {
        String k = kind == null || kind.isBlank() ? Meeting.KIND_DEPT : kind;
        if (!Meeting.KINDS.contains(k)) throw new MeetingException("종류는 과팅(DEPT) 또는 학팅(SCHOOL)이에요.");
        Member member = member(memberNo);
        schoolVerificationService.requireSchoolVerified(member);
        LocalDateTime now = LocalDateTime.now(clock);
        MeetingRestrictionResDto restriction = MeetingRestrictionResDto.of(warningService.restriction(memberNo, now));
        if (member.getSchool() == null) return new MeetingListResDto(now, List.of(), restriction);      // 관리자(학교 없음)
        List<Meeting> meetings = meetingRepository.findOpenBySchool(member.getSchool().getSchoolId(), k);
        // 공강 표시 (U6-a): 내 시간표만, 학기마다 한 번 읽고 메모리에서 확인. 관리자는 본인 시간표가 그 학교 모임과 상관없어서 항상 null
        Map<LocalDateTime, Boolean> classAt = "ROLE_ADMIN".equals(member.getRole()) || meetings.isEmpty() ? Map.of()
                : freeTimeService.classAtMeetings(memberNo, meetings.stream().map(Meeting::getMeetAt).toList());
        return new MeetingListResDto(now, meetings.stream().map(m -> new OpenMeetingResDto(m, classAt.get(m.getMeetAt()))).toList(), restriction);
    }

    @Override
    @Transactional(readOnly = true)
    public MeetingListResDto getOpenMeetings(Long memberNo, String kind, Long schoolId) {
        if (schoolId != null && "ROLE_ADMIN".equals(member(memberNo).getRole())) {
            School view = schoolRepository.findById(schoolId).filter(School::isActive).orElse(null);
            if (view != null) return getOpenMeetingsBySchool(view.getSchoolId(), kind);
        }
        return getOpenMeetings(memberNo, kind);
    }

    @Override
    @Transactional(readOnly = true)
    public MeetingListResDto getOpenMeetingsBySchool(Long schoolId, String kind) {
        String k = kind == null || kind.isBlank() ? Meeting.KIND_DEPT : kind;
        if (!Meeting.KINDS.contains(k)) throw new MeetingException("종류는 과팅(DEPT) 또는 학팅(SCHOOL)이에요.");
        List<Meeting> meetings = meetingRepository.findOpenBySchool(schoolId, k);
        return new MeetingListResDto(LocalDateTime.now(clock), meetings.stream().map(m -> new OpenMeetingResDto(m, null)).toList(), null);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ApplyResDto apply(Long memberNo, Long meetingId) {
        // 모임(풀) 행 잠금을 가장 먼저: 같은 모임의 신청·취소·매칭은 여기서 차례로
        Meeting meeting = meetingRepository.findForUpdate(meetingId).orElseThrow(() -> new MeetingException("없는 모임이에요.", HttpStatus.NOT_FOUND));
        Member member = member(memberNo);
        LocalDateTime now = LocalDateTime.now(clock);
        checkCanApply(member, meeting, now);
        String gender = member.getGender();
        if (applicationRepository.countByMeeting_MeetingIdAndStatusAndGender(meetingId, MeetingApplication.STATUS_WAITING, gender) >= meeting.getGenderCap()) {
            throw new MeetingException("이 모임은 " + ("MALE".equals(gender) ? "남성" : "여성") + " 신청이 마감됐어요. 다른 형태를 골라 보세요.", HttpStatus.CONFLICT);
        }
        if (applicationRepository.existsLeftInWeek(memberNo, meeting.getWeekStart())) {
            throw new MeetingException("이번 주에 매칭된 모임 참여를 취소해서 이번 주에는 다시 신청할 수 없어요. 다음 주 모임에 신청해 주세요.", HttpStatus.CONFLICT);
        }
        if (applicationRepository.existsActiveInWeek(memberNo, meeting.getWeekStart())) {
            throw new MeetingException("이번 주에 이미 신청한 모임이 있어요. 한 주에 하나만 신청할 수 있어요.", HttpStatus.CONFLICT);
        }

        MeetingApplication a = new MeetingApplication();
        a.setMeeting(meeting);
        a.setMember(member);
        a.setWeekStart(meeting.getWeekStart());
        a.setGender(gender);
        a.setDepartment(member.getDepartment() == null ? null : member.getDepartment().strip());
        a.setDepartmentKey(departmentKeyService.keyOf(member));       // 과팅 매칭은 이 값으로 (U4-7)
        a.setSchoolId(member.getSchool().getSchoolId());
        a.setApplyDate(now);
        a.setModDate(now);
        try {
            applicationRepository.saveAndFlush(a);
        } catch (DataIntegrityViolationException e) {
            // 다른 모임에 동시에 신청한 경우: DB UNIQUE(한 주에 하나)가 막음
            throw new MeetingException("이번 주에 이미 신청한 모임이 있어요. 한 주에 하나만 신청할 수 있어요.", HttpStatus.CONFLICT);
        }
        Long applicationId = a.getMeetingApplicationId();

        List<MeetingMatch> created = matchingService.run(meeting, now);
        Long matchId = created.stream().filter(mt -> mt.getMembers().stream().anyMatch(mm -> mm.getMember().getMemberNo().equals(memberNo)))
                .map(MeetingMatch::getMeetingMatchId).findFirst().orElse(null);

        FreeTimeService.ClassCheck check = freeTimeService.hasClassAtMeeting(memberNo, meeting.getMeetAt());
        String notice = !check.hasTimetable() ? "NO_TIMETABLE" : check.hasClass() ? "CLASS" : null;
        return new ApplyResDto(applicationId, matchId == null ? MeetingApplication.STATUS_WAITING : MeetingApplication.STATUS_MATCHED, matchId, notice);
    }

    // 신청 조건 (SPEC 9-3): 모집 중·마감 전·우리 학교 모임, 학교 인증, 만 19세, 성별, 대표 사진, 과팅은 학과
    private void checkCanApply(Member member, Meeting meeting, LocalDateTime now) {
        if (!Meeting.STATUS_OPEN.equals(meeting.getStatus()) || !meeting.getApplyEnd().isAfter(now)) {
            throw new MeetingException("모집 중인 모임이 아니에요.", HttpStatus.CONFLICT);
        }
        if ("ROLE_ADMIN".equals(member.getRole()) && member.getSchool() == null) {
            throw new MeetingException("관리자 계정은 미팅을 신청할 수 없어요.", HttpStatus.FORBIDDEN);
        }
        schoolVerificationService.requireSchoolVerified(member);
        School school = member.getSchool();
        if (meeting.getSchools().stream().noneMatch(s -> s.getSchoolId().equals(school.getSchoolId()))) {
            throw new MeetingException("우리 학교 모임이 아니에요.", HttpStatus.FORBIDDEN);
        }
        if (member.getBirthDate() == null) throw new MeetingException("생년월일을 먼저 입력해 주세요.");
        if (AgeUtil.age(member.getBirthDate(), now.toLocalDate()) < MIN_AGE) {
            throw new MeetingException("미팅은 만 19세 이상만 신청할 수 있어요.", HttpStatus.FORBIDDEN);
        }
        if (!"MALE".equals(member.getGender()) && !"FEMALE".equals(member.getGender())) {
            throw new MeetingException("미팅은 성별이 남성 또는 여성인 회원만 신청할 수 있어요.", HttpStatus.FORBIDDEN);
        }
        if (member.getPhotos().isEmpty()) throw new MeetingException("대표 사진을 먼저 올려 주세요.");
        // 경고 제한 (U5-4): 90일 안 경고 3회가 쌓인 시각부터 30일
        MeetingWarningService.Restriction r = warningService.restriction(member.getMemberNo(), now);
        if (r.until() != null) {
            throw new MeetingException("최근 경고가 " + r.limit() + "회 이상 쌓여 " + r.until().format(java.time.format.DateTimeFormatter.ofPattern("M월 d일 HH:mm"))
                    + "까지 미팅을 신청할 수 없어요.", HttpStatus.FORBIDDEN);
        }
        if (Meeting.KIND_DEPT.equals(meeting.getKind()) && (member.getDepartment() == null || member.getDepartment().isBlank())) {
            throw new MeetingException("과팅은 학과를 먼저 입력해 주세요.");
        }
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(Long memberNo, Long applicationId) {
        MeetingApplication a = applicationRepository.findById(applicationId)
                .filter(x -> x.getMember().getMemberNo().equals(memberNo))
                .orElseThrow(() -> new MeetingException("없는 신청이에요.", HttpStatus.NOT_FOUND));
        meetingRepository.findForUpdate(a.getMeeting().getMeetingId());
        if (applicationRepository.cancelWaiting(applicationId, MeetingApplication.REASON_USER, LocalDateTime.now(clock)) == 0) {
            throw new MeetingException("짝 찾는 중인 신청만 취소할 수 있어요. 매칭된 뒤에는 매칭 결과 화면에서 취소해 주세요.", HttpStatus.CONFLICT);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public MeetingStatsResDto getStats(Long memberNo, Long meetingId) {
        Member member = member(memberNo);
        schoolVerificationService.requireSchoolVerified(member);
        Meeting meeting = meetingRepository.findById(meetingId).orElseThrow(() -> new MeetingException("없는 모임이에요.", HttpStatus.NOT_FOUND));
        // 관리자(학교 없음)는 볼 학교의 모임 인원을 보기만 (2026-12-16): 내 그룹·내 성별 없이, 작은 그룹 숨김 규칙은 그대로
        boolean adminView = "ROLE_ADMIN".equals(member.getRole()) && member.getSchool() == null;
        if (!adminView && (member.getSchool() == null || meeting.getSchools().stream().noneMatch(s -> s.getSchoolId().equals(member.getSchool().getSchoolId())))) {
            throw new MeetingException("우리 학교 모임이 아니에요.", HttpStatus.FORBIDDEN);
        }
        boolean dept = Meeting.KIND_DEPT.equals(meeting.getKind());
        Map<Long, String> schoolNames = new HashMap<>();
        meeting.getSchools().forEach(s -> schoolNames.put(s.getSchoolId(), s.getSchoolName()));
        // 과팅은 학과 비교값으로 묶고(U4-7: 컴퓨터공학과/부·합친 학과가 한 그룹), 이름은 그 그룹에서 가장 많이 쓴 이름
        Map<String, Long> byGroup = new HashMap<>();
        Map<String, Map<String, Long>> names = new HashMap<>();
        long total = 0, myGender = 0;
        for (Object[] r : applicationRepository.countWaitingGroups(meetingId)) {
            long n = ((Number) r[3]).longValue();
            total += n;
            if (r[0].equals(member.getGender())) myGender += n;
            String group = !dept ? schoolNames.get(((Number) r[2]).longValue())
                    : r[4] != null ? (String) r[4] : r[1] == null ? null : departmentKeyService.keyOf(((Number) r[2]).longValue(), null, (String) r[1]);   // 채우기 전 신청
            if (group == null) continue;
            byGroup.merge(group, n, Long::sum);
            names.computeIfAbsent(group, k -> new HashMap<>()).merge(dept ? (String) r[1] : group, n, Long::sum);
        }
        String myKey = adminView ? null : dept ? departmentKeyService.keyOf(member) : member.getSchool().getSchoolName();
        String myGroup = myKey == null ? null : dept ? member.getDepartment().strip() : myKey;
        long mine = myKey == null ? 0 : byGroup.getOrDefault(myKey, 0L);
        boolean myUnder3 = mine < GROUP_SHOW_MIN;
        List<MeetingStatsResDto.Group> groups = new ArrayList<>();
        long other = 0;
        for (var e : byGroup.entrySet()) {
            if (e.getKey().equals(myKey)) continue;
            if (e.getValue() >= GROUP_SHOW_MIN) groups.add(new MeetingStatsResDto.Group(label(names.get(e.getKey())), e.getValue()));
            else other += e.getValue();
        }
        groups.sort(Comparator.comparingLong(MeetingStatsResDto.Group::count).reversed().thenComparing(MeetingStatsResDto.Group::label));
        return new MeetingStatsResDto(total, myGroup, myGroup == null || myUnder3 ? null : mine, myGroup != null && myUnder3, groups, other,
                !adminView && myGender >= meeting.getGenderCap());
    }

    // 그룹 안에서 가장 많이 쓴 이름 (같으면 가나다 앞)
    private static String label(Map<String, Long> names) {
        return names.entrySet().stream().min(Comparator.comparing((Map.Entry<String, Long> e) -> -e.getValue()).thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getKey).orElse("");
    }

    @Override
    @Transactional(readOnly = true)
    public List<MyMeetingResDto> getMine(Long memberNo) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<MyMeetingResDto> result = new ArrayList<>();
        for (MeetingApplication a : applicationRepository.findMine(memberNo, now.minusDays(7))) {
            MeetingMatch match = a.getMeetingMatchId() == null ? null : matchRepository.findById(a.getMeetingMatchId()).orElse(null);
            int step = switch (a.getStatus()) {
                case MeetingApplication.STATUS_WAITING -> 2;
                case MeetingApplication.STATUS_MATCHED -> match == null || MeetingMatch.STATUS_CANCELED.equals(match.getStatus()) ? 0
                        : !now.isBefore(a.getMeeting().getMeetAt()) ? 5
                        : MeetingMatch.STATUS_CONFIRMED.equals(match.getStatus()) ? 4 : 3;
                default -> 0;
            };
            result.add(new MyMeetingResDto(a.getMeetingApplicationId(), new MeetingResDto(a.getMeeting()), a.getStatus(), a.getCancelReason(), step,
                    match == null ? null : match.getMeetingMatchId(), match == null ? null : match.getStatus(),
                    match != null && memberNo.equals(match.getLeaderMemberNo()), match == null ? null : match.getLinkDeadline(),
                    match != null && leaderAcked(match), match == null ? null : leaderName(match)));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public MatchResDto getMatch(Long memberNo, Long matchId) {
        MeetingMatch match = matchRepository.findWithMembers(matchId).orElseThrow(() -> new MeetingException("없는 매칭이에요.", HttpStatus.NOT_FOUND));
        Optional<MeetingMatchMember> me = match.getMembers().stream().filter(mm -> mm.getMember().getMemberNo().equals(memberNo)).findFirst();
        // 같은 매칭의 2×N명만 (관리자도 여기서는 못 봄. 신고 처리 때 열람은 U5-4)
        if (me.isEmpty()) throw new MeetingException("이 매칭에 들어간 사람만 볼 수 있어요.", HttpStatus.FORBIDDEN);
        List<MatchResDto.Person> a = new ArrayList<>(), b = new ArrayList<>();
        for (MeetingMatchMember mm : match.getMembers()) {
            Member m = mm.getMember();
            List<String> photos = m.getPhotos().stream().map(p -> s3FileService.getUrl(p.getImageKey())).toList();
            MatchResDto.Person person = new MatchResDto.Person(new MemberProfileResDto(m, photos), m.getDepartment(), m.getMemberNo().equals(match.getLeaderMemberNo()), m.getMemberNo().equals(memberNo));
            ("A".equals(mm.getTeam()) ? a : b).add(person);
        }
        boolean leader = memberNo.equals(match.getLeaderMemberNo());
        boolean canceled = MeetingMatch.STATUS_CANCELED.equals(match.getStatus());
        LocalDateTime now = LocalDateTime.now(clock);
        boolean reportOpen = MeetingMatch.STATUS_CONFIRMED.equals(match.getStatus()) && settings.isNoShowReportOpen(match.getMeeting().getMeetAt(), now);
        return new MatchResDto(match.getMeetingMatchId(), new MeetingResDto(match.getMeeting()), match.getStatus(), match.getLeaderMemberNo(),
                match.getLinkDeadline(), me.get().getTeam(), a, b,
                canceled ? null : match.getOpenChatUrl(), match.getLinkDate(), canceled ? null : match.getCafePlaceId(),
                leader && !canceled ? cafeService.recommended(match.getMeeting().getMeetingId()) : List.of(),
                match.getCancelReason(), leaderAcked(match),
                !canceled && now.isBefore(match.getMeeting().getMeetAt()),
                !canceled && settings.isLateCancel(match.getMeeting().getMeetAt(), now),
                reportOpen, settings.noShowReportUntil(match.getMeeting().getMeetAt()),
                reportOpen || MeetingMatch.STATUS_CONFIRMED.equals(match.getStatus()) ? noShowRepository.findTargetsByReporter(matchId, memberNo) : List.of());
    }

    private static boolean leaderAcked(MeetingMatch match) {
        return match.getMembers().stream().anyMatch(mm -> mm.getMember().getMemberNo().equals(match.getLeaderMemberNo()) && mm.getLeaderAckDate() != null);
    }

    private static String leaderName(MeetingMatch match) {
        return match.getMembers().stream().filter(mm -> mm.getMember().getMemberNo().equals(match.getLeaderMemberNo()))
                .map(mm -> mm.getMember().getName()).findFirst().orElse(null);
    }

    @Override
    public void block(Long memberNo, Long targetNo) {
        if (targetNo == null || targetNo.equals(memberNo)) throw new MeetingException("차단할 회원을 골라 주세요.");
        Member target = memberRepository.findById(targetNo).orElseThrow(() -> new MeetingException("없는 회원이에요.", HttpStatus.NOT_FOUND));
        if (blockRepository.existsByMemberNoAndBlocked_MemberNo(memberNo, targetNo)) return;
        MemberBlock b = new MemberBlock();
        b.setMemberNo(memberNo);
        b.setBlocked(target);
        b.setRegDate(LocalDateTime.now(clock));
        try {
            blockRepository.saveAndFlush(b);
        } catch (DataIntegrityViolationException ignored) {
            // 같은 요청이 동시에 두 번: 이미 차단됨
        }
    }

    @Override
    public void unblock(Long memberNo, Long targetNo) {
        blockRepository.findByMemberNoAndBlocked_MemberNo(memberNo, targetNo).ifPresent(blockRepository::delete);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockResDto> getBlocks(Long memberNo) {
        return blockRepository.findMine(memberNo).stream().map(b -> new BlockResDto(b.getBlocked().getMemberNo(),
                Member.STATUS_WITHDRAWN.equals(b.getBlocked().getStatus()) ? "탈퇴한 사용자" : b.getBlocked().getName(), b.getRegDate())).toList();
    }

    private Member member(Long memberNo) {
        return memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원 번호 없음"));
    }
}
