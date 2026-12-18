package web.mvc.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import web.mvc.domain.Member;
import web.mvc.domain.TimetableCatalogHidden;
import web.mvc.domain.TimetableCatalogSetting;
import web.mvc.domain.TimetableCourse;
import web.mvc.domain.TimetableSemester;
import web.mvc.dto.timetable.CatalogSettingResDto;
import web.mvc.exception.TimetableException;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.TimetableCatalogHiddenRepository;
import web.mvc.repository.TimetableCatalogSettingRepository;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.service.TimetableCatalogService;
import web.mvc.text.ContactPatternChecker;
import web.mvc.service.DepartmentKeyService;
import web.mvc.util.SemesterCalendar;
import web.mvc.util.TimetableShareHash;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 과목 목록에 셀 시간표 표시 (SPEC 7-6)
 * - 학기에 표시를 붙이는 조건: 안내를 봤고 "쓰지 않기"가 아님 + 학교 인증 + 이번 학기 이후. 하나라도 아니면 지움
 * - 묶음 비교값(share_hash)은 여기에 학과 있음 + 시간 있는 과목 3개 이상 + 연락처 없음까지 맞아야 붙음
 * - 과목 비교값(course_key)은 그 과목에 연락처가 있으면 비움
 * - 정지 회원은 표시를 그대로 두고 목록 쿼리에서 뺌 → 정지가 풀리면 저절로 다시 셈
 * - 동시 요청: 같은 회원의 변경은 회원 행 잠금으로 차례로. 잠금을 얻은 뒤 읽어야 먼저 끝난 변경이 보이므로 READ COMMITTED
 */
@Slf4j
@Service
@Transactional
public class TimetableCatalogServiceImpl implements TimetableCatalogService {

    private final TimetableCatalogSettingRepository settingRepository;
    private final TimetableCatalogHiddenRepository hiddenRepository;
    private final TimetableSemesterRepository semesterRepository;
    private final TimetableCourseRepository courseRepository;
    private final MemberRepository memberRepository;
    private final ContactPatternChecker contactPatternChecker;
    private final Clock clock;
    private final int minCourses;
    private final TransactionTemplate readCommitted;
    private final DepartmentKeyService departmentKeyService;

    public TimetableCatalogServiceImpl(TimetableCatalogSettingRepository settingRepository, TimetableCatalogHiddenRepository hiddenRepository,
                                       TimetableSemesterRepository semesterRepository, TimetableCourseRepository courseRepository,
                                       MemberRepository memberRepository, ContactPatternChecker contactPatternChecker, Clock clock,
                                       PlatformTransactionManager transactionManager, @Value("${timetable.catalog.min-courses:3}") int minCourses,
                                       DepartmentKeyService departmentKeyService) {
        this.settingRepository = settingRepository;
        this.hiddenRepository = hiddenRepository;
        this.semesterRepository = semesterRepository;
        this.courseRepository = courseRepository;
        this.memberRepository = memberRepository;
        this.contactPatternChecker = contactPatternChecker;
        this.clock = clock;
        this.minCourses = minCourses;
        this.departmentKeyService = departmentKeyService;
        this.readCommitted = new TransactionTemplate(transactionManager);
        this.readCommitted.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogSettingResDto getSetting(Long memberNo) {
        return toResDto(settingRepository.findById(memberNo).orElse(null));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CatalogSettingResDto seeNotice(Long memberNo) {
        Member member = lockVerified(memberNo);
        TimetableCatalogSetting setting = settingRepository.findById(memberNo).orElse(null);
        if (setting != null) return toResDto(setting);
        return save(member, newSetting(memberNo), false);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CatalogSettingResDto setExcluded(Long memberNo, Boolean excluded) {
        if (excluded == null) throw new TimetableException("설정 값을 보내 주세요.");
        Member member = lockVerified(memberNo);
        return save(member, settingRepository.findById(memberNo).orElseGet(() -> newSetting(memberNo)), excluded);
    }

    // 관리자는 학교가 없어서 과목 목록을 쓰지 않음
    private Member lockVerified(Long memberNo) {
        lock(memberNo);
        Member member = member(memberNo);
        if (!member.isSchoolVerified()) throw new TimetableException("학교 인증을 한 회원만 쓸 수 있어요.");
        return member;
    }

    private TimetableCatalogSetting newSetting(Long memberNo) {
        TimetableCatalogSetting s = new TimetableCatalogSetting();
        s.setMemberNo(memberNo);
        s.setNoticeDate(LocalDateTime.now(clock));
        return s;
    }

    private CatalogSettingResDto save(Member member, TimetableCatalogSetting setting, boolean excluded) {
        setting.setExcluded(excluded);
        setting.setModDate(LocalDateTime.now(clock));
        settingRepository.saveAndFlush(setting);
        refreshAll(member);
        return toResDto(setting);
    }

    private static CatalogSettingResDto toResDto(TimetableCatalogSetting s) {
        return new CatalogSettingResDto(s != null, s != null && s.isExcluded());
    }

    @Override
    public void lock(Long memberNo) {
        if (memberRepository.lockByMemberNo(memberNo) == null) throw new TimetableException("회원을 찾을 수 없어요.", HttpStatus.NOT_FOUND);
    }

    @Override
    public void refresh(TimetableSemester semester) {
        apply(semester, member(semester.getMemberNo()), isCounted(semester.getMemberNo()));
    }

    @Override
    public void refreshAdmin(TimetableSemester semester) {
        if (semester.getMemberNo() != null) throw new IllegalArgumentException("관리자 등록분이 아님");
        applyAdmin(semester);
    }

    @Override
    public void onDepartmentChanged(Long memberNo) {
        lock(memberNo);                                       // 바꾼 학과도 이때 같이 저장됨
        refreshAll(member(memberNo));
    }

    @Override
    public void onSchoolChanged(Long memberNo) {
        lock(memberNo);
        refreshAll(member(memberNo));
    }

    @Override
    public void onDepartmentKeysChanged(Long schoolId) {
        for (Long memberNo : semesterRepository.findMembersMarkedInSchool(schoolId)) {
            Member member = member(memberNo);
            String key = departmentKeyService.keyOf(member);
            List<TimetableSemester> rows = semesterRepository.findAllOfMember(memberNo).stream().filter(s -> schoolId.equals(s.getShareSchoolId())).toList();
            if (rows.stream().allMatch(s -> Objects.equals(s.getShareDepartmentKey(), key))) continue;
            lock(memberNo);
            boolean counted = isCounted(memberNo);
            rows.forEach(s -> keepHidden(s, t -> apply(t, member, counted), true));
        }
        for (TimetableSemester s : semesterRepository.findAdminRowsOfSchool(schoolId)) {
            String key = departmentKeyService.keyOf(schoolId, null, s.getShareDepartment());
            if (key != null && !key.equals(s.getShareDepartmentKey())) keepHidden(s, this::applyAdmin, true);
        }
    }

    @Override
    public void onWithdraw(Long memberNo) {
        settingRepository.deleteByMemberNo(memberNo);
    }

    private void refreshAll(Member member) {
        boolean counted = isCounted(member.getMemberNo());
        semesterRepository.findAllOfMember(member.getMemberNo()).forEach(s -> apply(s, member, counted));
    }

    // 조건이 맞으면 표시를 붙이고, 아니면 지움
    private void apply(TimetableSemester s, Member member, boolean counted) {
        if (!counted || !member.isSchoolVerified() || isPast(s)) {
            s.setShareSchoolId(null);
            s.setShareDepartment(null);
            s.setShareDepartmentKey(null);
            s.setShareHash(null);
            s.setShareKeyVersion(null);
            return;
        }
        List<TimetableCourse> courses = courseRepository.findAllOfSemester(s.getTimetableSemesterId());
        boolean contact = false;
        for (TimetableCourse c : courses) {
            boolean bad = hasContact(c);
            setKeys(c, !bad);
            contact |= bad;
        }
        String departmentKey = departmentKeyService.keyOf(member);
        boolean bundle = departmentKey != null && !contact && courses.stream().filter(c -> !c.getTimes().isEmpty()).count() >= minCourses;
        s.setShareSchoolId(member.getSchool().getSchoolId());
        s.setShareDepartment(member.getDepartment());
        s.setShareDepartmentKey(departmentKey);
        s.setShareHash(bundle ? hashOf(courses) : null);
        s.setShareKeyVersion(TimetableShareHash.VERSION);
    }

    // 관리자 등록분: 개수·연락처 조건 없이 그대로. 과목만 모아 둔 행은 묶음이 아님
    private void applyAdmin(TimetableSemester s) {
        List<TimetableCourse> courses = courseRepository.findAllOfSemester(s.getTimetableSemesterId());
        courses.forEach(c -> setKeys(c, true));
        String departmentKey = departmentKeyService.keyOf(s.getShareSchoolId(), null, s.getShareDepartment());
        if (departmentKey != null) s.setShareDepartmentKey(departmentKey);
        s.setShareHash(TimetableSemester.TITLE_COURSES.equals(s.getShareTitle()) ? null : hashOf(courses));
        s.setShareKeyVersion(TimetableShareHash.VERSION);
    }

    private void setKeys(TimetableCourse c, boolean counted) {
        c.setNameKey(TimetableShareHash.nameKey(c.getName()));
        c.setCourseKey(counted ? TimetableShareHash.courseKey(hashInput(c)) : null);
    }

    private boolean hasContact(TimetableCourse c) {
        return contactPatternChecker.containsContact(c.getName()) || contactPatternChecker.containsContact(c.getProfessor())
                || contactPatternChecker.containsContact(c.getRoom());
    }

    // 시간표 내용의 비교값 (과목이 없으면 null)
    static String hashOf(List<TimetableCourse> courses) {
        return TimetableShareHash.of(courses.stream().map(TimetableCatalogServiceImpl::hashInput).toList());
    }

    private static TimetableShareHash.Course hashInput(TimetableCourse c) {
        return new TimetableShareHash.Course(c.getName(),
                c.getTimes().stream().map(t -> new TimetableShareHash.Slot(t.getDayOfWeek(), t.getStartTime(), t.getEndTime())).toList());
    }

    // ── 비교값 규칙이 바뀌었을 때 ──

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public RecalculateResult recalculateOldKeys() {
        int version = TimetableShareHash.VERSION;
        int done = 0;
        int failed = 0;
        for (Long memberNo : semesterRepository.findMembersWithOldKeys(version)) {
            boolean ok = inTransaction(() -> {
                lock(memberNo);
                Member member = member(memberNo);
                boolean counted = isCounted(memberNo);
                semesterRepository.findAllOfMember(memberNo).stream().filter(s -> isOld(s, version))
                        .forEach(s -> keepHidden(s, t -> apply(t, member, counted)));
            });
            if (ok) done++;
            else failed++;
        }
        for (Long semesterId : semesterRepository.findAdminRowsWithOldKeys(version)) {
            boolean ok = inTransaction(() -> semesterRepository.findById(semesterId).filter(s -> isOld(s, version)).ifPresent(s -> keepHidden(s, this::applyAdmin)));
            if (ok) done++;
            else failed++;
        }
        if (failed == 0) readCommitted.executeWithoutResult(status -> hiddenRepository.deleteOtherVersions(version));
        return new RecalculateResult(done, failed);
    }

    // 한 명이 실패해도 나머지는 계속 (로그에는 종류만, 회원 번호·내용 없음)
    private boolean inTransaction(Runnable work) {
        try {
            readCommitted.executeWithoutResult(status -> work.run());
            return true;
        } catch (RuntimeException e) {
            log.warn("시간표 비교값 다시 계산 실패 ({})", e.getClass().getSimpleName());
            return false;
        }
    }

    private static boolean isOld(TimetableSemester s, int version) {
        return s.getShareSchoolId() != null && (s.getShareKeyVersion() == null || s.getShareKeyVersion() != version);
    }

    // 다시 계산하기 전 값이 숨겨져 있었으면 새 값도 숨김
    private void keepHidden(TimetableSemester s, Consumer<TimetableSemester> recalculate) {
        keepHidden(s, recalculate, false);
    }

    // sameVersion: 규칙 번호는 그대로인데 학과 비교값만 바뀐 경우(합치기 등)에도 숨김을 새 값으로 옮김
    private void keepHidden(TimetableSemester s, Consumer<TimetableSemester> recalculate, boolean sameVersion) {
        Long schoolId = s.getShareSchoolId();
        String oldDepartment = s.getShareDepartmentKey();
        String oldHash = s.getShareHash();
        List<TimetableCourse> courses = courseRepository.findAllOfSemester(s.getTimetableSemesterId());
        Map<TimetableCourse, String> oldKeys = new HashMap<>();
        courses.forEach(c -> oldKeys.put(c, c.getCourseKey()));

        recalculate.accept(s);
        if (s.getShareSchoolId() == null) return;
        moveHidden(TimetableCatalogHidden.KIND_BUNDLE, schoolId, s, oldDepartment, oldHash, s.getShareDepartmentKey(), s.getShareHash(), sameVersion);
        courses.forEach(c -> moveHidden(TimetableCatalogHidden.KIND_COURSE, schoolId, s, "", oldKeys.get(c), "", c.getCourseKey(), sameVersion));
    }

    private void moveHidden(String kind, Long schoolId, TimetableSemester s, String oldDepartment, String oldKey, String newDepartment, String newKey, boolean sameVersion) {
        if (oldKey == null || newKey == null || oldDepartment == null || newDepartment == null) return;
        if (!schoolId.equals(s.getShareSchoolId())) return;
        hiddenRepository.findOne(kind, schoolId, s.getYear(), s.getTerm(), oldDepartment, oldKey)
                .filter(old -> sameVersion || old.getKeyVersion() != TimetableShareHash.VERSION)
                .ifPresent(old -> {
                    if (sameVersion) {                                   // 같은 규칙 번호 안에서 옮김(합치기 등): 옛 값은 이제 아무도 안 씀
                        if (oldDepartment.equals(newDepartment) && oldKey.equals(newKey)) return;
                        hiddenRepository.delete(old);
                    }
                    if (hiddenRepository.findOne(kind, schoolId, s.getYear(), s.getTerm(), newDepartment, newKey).isPresent()) return;
                    TimetableCatalogHidden h = new TimetableCatalogHidden();
                    h.setKind(kind);
                    h.setSchoolId(schoolId);
                    h.setYear(s.getYear());
                    h.setTerm(s.getTerm());
                    h.setDepartmentKey(newDepartment);
                    h.setContentKey(newKey);
                    h.setKeyVersion(TimetableShareHash.VERSION);
                    h.setSummary(old.getSummary());
                    h.setHiddenDate(old.getHiddenDate());              // 보관 기간은 처음 숨긴 날부터
                    hiddenRepository.saveAndFlush(h);
                });
    }

    // ── 공용 ──

    private boolean isPast(TimetableSemester s) {
        return SemesterCalendar.isBefore(s.getYear(), s.getTerm(), SemesterCalendar.currentOf(LocalDate.now(clock)));
    }

    // 안내를 봤고 "쓰지 않기"가 아닌 회원만 셈
    private boolean isCounted(Long memberNo) {
        return settingRepository.findById(memberNo).map(s -> !s.isExcluded()).orElse(false);
    }

    private Member member(Long memberNo) {
        return memberRepository.findById(memberNo).orElseThrow(() -> new TimetableException("회원을 찾을 수 없어요.", HttpStatus.NOT_FOUND));
    }
}
