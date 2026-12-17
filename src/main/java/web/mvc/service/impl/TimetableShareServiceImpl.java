package web.mvc.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Member;
import web.mvc.domain.MemberAgreement;
import web.mvc.domain.TimetableCourse;
import web.mvc.domain.TimetableSemester;
import web.mvc.domain.TimetableShareHidden;
import web.mvc.domain.TimetableShareSetting;
import web.mvc.dto.timetable.ShareStatusResDto;
import web.mvc.dto.timetable.ShareStatusResDto.Reason;
import web.mvc.exception.TimetableException;
import web.mvc.repository.MemberAgreementRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.repository.TimetableShareHiddenRepository;
import web.mvc.repository.TimetableShareReportRepository;
import web.mvc.repository.TimetableShareSettingRepository;
import web.mvc.service.TimetableShareService;
import web.mvc.text.ContactPatternChecker;
import web.mvc.util.DepartmentKey;
import web.mvc.util.SemesterCalendar;
import web.mvc.util.TimetableShareHash;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 시간표 공유 (SPEC 7-6)
 * - 공유 표시를 붙이는 조건: 공유 켬 + 학교 인증 + 학과 있음 + 이번 학기 이후 + 시간 있는 과목 3개 이상 + 연락처 없음. 하나라도 아니면 표시를 지움
 * - 정지 회원은 표시를 그대로 두고 목록 쿼리(findShareGroups)에서 뺌 → 정지가 풀리면 저절로 다시 나옴
 * - 숨김(share_hidden_id)은 여기서 건드리지 않음 → 내용을 고치거나 공유를 껐다 켜도 안 풀림
 * - 동시 요청: 같은 회원의 변경은 회원 행 잠금으로 차례로. 잠금을 얻은 뒤 읽어야 먼저 끝난 변경이 보이므로 READ COMMITTED
 */
@Service
@Transactional
public class TimetableShareServiceImpl implements TimetableShareService {

    private final TimetableShareSettingRepository settingRepository;
    private final TimetableShareHiddenRepository hiddenRepository;
    private final TimetableShareReportRepository reportRepository;
    private final TimetableSemesterRepository semesterRepository;
    private final TimetableCourseRepository courseRepository;
    private final MemberRepository memberRepository;
    private final MemberAgreementRepository agreementRepository;
    private final ContactPatternChecker contactPatternChecker;
    private final Clock clock;
    private final int minCourses;
    private final String agreementVersion;

    public TimetableShareServiceImpl(TimetableShareSettingRepository settingRepository, TimetableShareHiddenRepository hiddenRepository,
                                     TimetableShareReportRepository reportRepository, TimetableSemesterRepository semesterRepository,
                                     TimetableCourseRepository courseRepository, MemberRepository memberRepository,
                                     MemberAgreementRepository agreementRepository, ContactPatternChecker contactPatternChecker, Clock clock,
                                     @Value("${timetable.share.min-courses:3}") int minCourses,
                                     @Value("${agreement.version.timetable-share:v1}") String agreementVersion) {
        this.settingRepository = settingRepository;
        this.hiddenRepository = hiddenRepository;
        this.reportRepository = reportRepository;
        this.semesterRepository = semesterRepository;
        this.courseRepository = courseRepository;
        this.memberRepository = memberRepository;
        this.agreementRepository = agreementRepository;
        this.contactPatternChecker = contactPatternChecker;
        this.clock = clock;
        this.minCourses = minCourses;
        this.agreementVersion = agreementVersion;
    }

    @Override
    @Transactional(readOnly = true)
    public ShareStatusResDto getStatus(Long memberNo) {
        return status(member(memberNo));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ShareStatusResDto setShared(Long memberNo, boolean shared) {
        lock(memberNo);
        Member member = member(memberNo);
        if (shared && !member.isSchoolVerified()) throw new TimetableException("학교 인증을 한 회원만 공유할 수 있어요.");

        TimetableShareSetting setting = settingRepository.findById(memberNo).orElseGet(() -> {
            TimetableShareSetting s = new TimetableShareSetting();
            s.setMemberNo(memberNo);
            return s;
        });
        setting.setShared(shared);
        setting.setModDate(LocalDateTime.now(clock));
        settingRepository.saveAndFlush(setting);
        if (shared) recordAgreement(member);
        refreshAll(member, shared);
        return status(member);
    }

    @Override
    public void lock(Long memberNo) {
        if (memberRepository.lockByMemberNo(memberNo) == null) throw new TimetableException("회원을 찾을 수 없어요.", HttpStatus.NOT_FOUND);
    }

    @Override
    public void refresh(TimetableSemester semester) {
        apply(semester, member(semester.getMemberNo()), isShared(semester.getMemberNo()));
    }

    @Override
    public void onDepartmentChanged(Long memberNo) {
        lock(memberNo);                                       // 바꾼 학과도 이때 같이 저장됨
        refreshAll(member(memberNo), isShared(memberNo));
    }

    @Override
    public void onSchoolChanged(Long memberNo) {
        settingRepository.deleteByMemberNo(memberNo);
        semesterRepository.clearShareOfMember(memberNo);
    }

    @Override
    public void onWithdraw(Long memberNo) {
        settingRepository.deleteByMemberNo(memberNo);
        reportRepository.deleteByMemberNo(memberNo);          // 내가 한 신고 (이미 숨겨진 것은 그대로)
    }

    private void refreshAll(Member member, boolean shared) {
        semesterRepository.findAllOfMember(member.getMemberNo()).forEach(s -> apply(s, member, shared));
    }

    // 조건이 맞으면 표시를 붙이고, 아니면 지움
    private void apply(TimetableSemester s, Member member, boolean shared) {
        List<TimetableCourse> courses = shared ? courseRepository.findAllOfSemester(s.getTimetableSemesterId()) : List.of();
        if (isPast(s) || blockedReason(member, shared, courses) != null) {
            s.setShareSchoolId(null);
            s.setShareDepartment(null);
            s.setShareDepartmentKey(null);
            s.setShareHash(null);
            return;
        }
        s.setShareSchoolId(member.getSchool().getSchoolId());
        s.setShareDepartment(member.getDepartment());
        s.setShareDepartmentKey(DepartmentKey.of(member.getDepartment()));
        s.setShareHash(hashOf(courses));
    }

    // 공유 표시를 붙일 수 없는 이유 (없으면 null). 화면 안내와 같은 기준
    private Reason blockedReason(Member member, boolean shared, List<TimetableCourse> courses) {
        if (!shared) return Reason.OFF;
        if (!member.isSchoolVerified()) return Reason.NO_SCHOOL;
        if (DepartmentKey.of(member.getDepartment()) == null) return Reason.NO_DEPARTMENT;
        if (courses.stream().filter(c -> !c.getTimes().isEmpty()).count() < minCourses) return Reason.FEW_COURSES;
        if (courses.stream().anyMatch(this::hasContact)) return Reason.CONTACT;
        return null;
    }

    private boolean hasContact(TimetableCourse c) {
        return contactPatternChecker.containsContact(c.getName()) || contactPatternChecker.containsContact(c.getProfessor())
                || contactPatternChecker.containsContact(c.getRoom());
    }

    // 시간표 내용의 해시 (과목이 없으면 null)
    static String hashOf(List<TimetableCourse> courses) {
        return TimetableShareHash.of(courses.stream().map(TimetableShareServiceImpl::hashInput).toList());
    }

    private static TimetableShareHash.Course hashInput(TimetableCourse c) {
        return new TimetableShareHash.Course(c.getName(), c.getRoom(),
                c.getTimes().stream().map(t -> new TimetableShareHash.Slot(t.getDayOfWeek(), t.getStartTime(), t.getEndTime())).toList());
    }

    private boolean isPast(TimetableSemester s) {
        return SemesterCalendar.isBefore(s.getYear(), s.getTerm(), SemesterCalendar.currentOf(LocalDate.now(clock)));
    }

    private boolean isShared(Long memberNo) {
        return settingRepository.findById(memberNo).map(TimetableShareSetting::isShared).orElse(false);
    }

    private ShareStatusResDto status(Member member) {
        Boolean shared = settingRepository.findById(member.getMemberNo()).map(TimetableShareSetting::isShared).orElse(null);
        List<ShareStatusResDto.Semester> semesters = semesterRepository.findAllOfMember(member.getMemberNo()).stream()
                .filter(s -> !isPast(s))
                .sorted(Comparator.comparingInt(TimetableSemester::getYear).thenComparingInt(s -> TimetableSemester.TERMS.indexOf(s.getTerm())))
                .map(s -> {
                    Reason reason = blockedReason(member, Boolean.TRUE.equals(shared), courseRepository.findAllOfSemester(s.getTimetableSemesterId()));
                    String hiddenBy = reason == null ? hiddenBy(s) : null;
                    if (hiddenBy != null) reason = Reason.HIDDEN;
                    return new ShareStatusResDto.Semester(s.getYear(), s.getTerm(), reason == null, reason, hiddenBy);
                }).toList();
        return new ShareStatusResDto(shared, member.getDepartment(), semesters);
    }

    // 숨겨졌으면 이유: 숨길 때 같은 묶음이었거나(고쳐도 유지), 지금 내용이 숨긴 묶음과 같음. 아니면 null
    private String hiddenBy(TimetableSemester s) {
        return (s.getShareHiddenId() != null ? hiddenRepository.findById(s.getShareHiddenId())
                : hiddenRepository.findGroup(s.getShareSchoolId(), s.getYear(), s.getTerm(), s.getShareDepartmentKey(), s.getShareHash()))
                .map(TimetableShareHidden::getReason).orElse(null);
    }

    // 동의 기록은 약관 버전마다 한 번
    private void recordAgreement(Member member) {
        boolean exists = agreementRepository.findByMember_MemberNo(member.getMemberNo()).stream()
                .anyMatch(a -> MemberAgreement.TIMETABLE_SHARE.equals(a.getAgreementType()) && Objects.equals(agreementVersion, a.getAgreementVersion()));
        if (exists) return;
        MemberAgreement agreement = new MemberAgreement();
        agreement.setMember(member);
        agreement.setAgreementType(MemberAgreement.TIMETABLE_SHARE);
        agreement.setAgreementVersion(agreementVersion);
        agreement.setAgreeDate(LocalDateTime.now(clock));
        agreementRepository.save(agreement);
    }

    private Member member(Long memberNo) {
        return memberRepository.findById(memberNo).orElseThrow(() -> new TimetableException("회원을 찾을 수 없어요.", HttpStatus.NOT_FOUND));
    }
}
