package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Member;
import web.mvc.domain.TimetableCourse;
import web.mvc.domain.TimetableSemester;
import web.mvc.domain.TimetableShareHidden;
import web.mvc.domain.TimetableShareReport;
import web.mvc.dto.timetable.*;
import web.mvc.exception.TimetableException;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.repository.TimetableShareHiddenRepository;
import web.mvc.repository.TimetableShareReportRepository;
import web.mvc.service.TimetableService;
import web.mvc.service.TimetableShareService;
import web.mvc.service.TimetableSharedService;
import web.mvc.util.DepartmentKey;
import web.mvc.util.SemesterCalendar;
import web.mvc.util.TimetableShareHash;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 공유된 시간표 목록·미리보기·가져오기·신고 (SPEC 7-6)
 * - 볼 수 있는지는 요청마다 서버에서 다시 확인: 활동 중 + 학교 인증 + 학과 있음 + 이번 학기 이후. 학교·학과는 요청이 아니라 회원 정보에서 읽음
 *   (정지·미인증은 JWTFilter가 먼저 401·403으로 막고, 여기서도 404로 한 번 더 막음)
 * - 내용은 원본 시간표에서 읽음. 같은 묶음에서 교수·학점이 다르면 관리자 등록분, 없으면 한 명의 것을 씀
 * - 정렬: 쓰는 사람 많은 순 → 과목 이름순 (언제 공유했는지 짐작할 수 있는 순서는 쓰지 않음)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TimetableSharedServiceImpl implements TimetableSharedService {

    static final int MAX_LIST = 100;
    static final String MERGE = "MERGE";
    static final String REPLACE = "REPLACE";
    private static final Pattern KEY = Pattern.compile("[0-9a-f]{64}");

    private final TimetableSemesterRepository semesterRepository;
    private final TimetableCourseRepository courseRepository;
    private final MemberRepository memberRepository;
    private final TimetableService timetableService;
    private final TimetableShareService timetableShareService;
    private final TimetableShareReportRepository reportRepository;
    private final TimetableShareHiddenRepository hiddenRepository;
    private final Clock clock;

    @Value("${timetable.share.report-hide-threshold:3}") private int hideThreshold;

    // 보는 사람의 범위: 학교·학기·학과 비교값(학과가 없으면 null)
    private record Scope(Member member, Long schoolId, int year, String term, String departmentKey) {
    }

    @Override
    public SharedListResDto getList(Long memberNo, int year, String term) {
        Scope scope = scope(memberNo, year, term);
        String department = scope.member().getDepartment();
        if (scope.departmentKey() == null) return new SharedListResDto(null, List.of());

        List<ShareGroup> groups = semesterRepository.findShareGroups(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey());
        if (groups.isEmpty()) return new SharedListResDto(department, List.of());
        Map<Long, List<TimetableCourse>> courses = courseRepository.findAllOfSemesters(groups.stream().map(ShareGroup::contentSemesterId).toList()).stream()
                .collect(Collectors.groupingBy(c -> c.getSemester().getTimetableSemesterId()));
        Map<String, List<String>> titles = titles(scope);
        String myHash = myHash(scope);

        List<SharedListResDto.Item> items = groups.stream().map(g -> {
            List<TimetableCourse> list = courses.getOrDefault(g.contentSemesterId(), List.of());
            return new SharedListResDto.Item(g.hash(), g.userCount(), g.adminSemesterId() != null, titles.getOrDefault(g.hash(), List.of()),
                    g.hash().equals(myHash), credits(list), list.stream().map(TimetableCourse::getName).sorted().toList());
        }).sorted(Comparator.comparingLong(SharedListResDto.Item::users).reversed()
                .thenComparing(i -> String.join("\n", i.courseNames())).thenComparing(SharedListResDto.Item::key)).limit(MAX_LIST).toList();
        return new SharedListResDto(department, items);
    }

    @Override
    public SharedPreviewResDto getPreview(Long memberNo, int year, String term, String key) {
        Scope scope = scope(memberNo, year, term);
        ShareGroup group = group(scope, key);
        List<TimetableCourse> courses = courseRepository.findAllOfSemester(group.contentSemesterId());
        List<TimetableCourse> my = myCourses(scope);
        return new SharedPreviewResDto(key, group.userCount(), group.adminSemesterId() != null, titles(scope).getOrDefault(key, List.of()),
                key.equals(TimetableShareServiceImpl.hashOf(my)), credits(courses),
                courses.stream().sorted(Comparator.comparing(TimetableCourse::getName)).map(TimetableSharedServiceImpl::preview).toList(),
                new SharedPreviewResDto.Replace(my.size(), (int) my.stream().filter(c -> c.getGrade() != null).count()));
    }

    // 회원 행을 먼저 잠그고 묶음을 다시 찾아 복사 (그 사이 공유를 끄거나 숨기면 404). 과목 추가·수정과 같은 잠금이라 해시가 어긋나지 않음
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportResDto importTo(Long memberNo, int year, String term, String key, ImportReqDto dto) {
        timetableShareService.lock(memberNo);
        Scope scope = scope(memberNo, year, term);
        ShareGroup group = group(scope, key);
        String mode = dto.getMode() == null ? "" : dto.getMode().strip().toUpperCase(Locale.ROOT);
        if (!MERGE.equals(mode) && !REPLACE.equals(mode)) throw new TimetableException("합치기나 덮어쓰기를 골라 주세요.");
        if (REPLACE.equals(mode) && (dto.getExpectedCourses() == null || dto.getExpectedGrades() == null)) {
            throw new TimetableException("지워질 과목을 먼저 확인해 주세요.");
        }
        List<TimetableCourse> courses = courseRepository.findAllOfSemester(group.contentSemesterId());
        if (!key.equals(TimetableShareServiceImpl.hashOf(courses))) throw notFound();        // 읽는 사이 주인이 내용을 바꿈
        if (key.equals(myHash(scope))) throw new TimetableException("지금 내 시간표와 같아요.", HttpStatus.CONFLICT);

        List<CourseReqDto> copies = courses.stream().map(TimetableSharedServiceImpl::copy).toList();
        return MERGE.equals(mode) ? timetableService.mergeShared(memberNo, scope.year(), scope.term(), copies)
                : timetableService.replaceWithShared(memberNo, scope.year(), scope.term(), copies, dto.getExpectedCourses(), dto.getExpectedGrades());
    }

    // 회원 행 → 묶음 행 순서로 잠금. 묶음 행을 잠가야 동시에 온 신고를 빠짐없이 셈 (READ COMMITTED: 먼저 끝난 신고·숨김이 보임)
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void report(Long memberNo, int year, String term, String key) {
        timetableShareService.lock(memberNo);
        Scope scope = scope(memberNo, year, term);
        group(scope, key);                                                                  // 볼 수 없는 key면 404 (잠그기 전에)
        semesterRepository.lockShareGroup(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey(), key);
        ShareGroup group = group(scope, key);                                               // 기다리는 사이 숨겨졌으면 404
        if (key.equals(myHash(scope))) throw new TimetableException("내가 쓰는 시간표는 신고할 수 없어요.");
        if (reportRepository.existsOfMember(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey(), key, memberNo)) {
            throw new TimetableException("이미 신고했어요.", HttpStatus.CONFLICT);
        }
        TimetableShareReport report = new TimetableShareReport();
        report.setSchoolId(scope.schoolId());
        report.setYear(scope.year());
        report.setTerm(scope.term());
        report.setDepartmentKey(scope.departmentKey());
        report.setShareHash(key);
        report.setMemberNo(memberNo);
        report.setRegDate(LocalDateTime.now(clock));
        reportRepository.saveAndFlush(report);

        if (group.adminSemesterId() != null) return;                                        // 관리자가 등록한 학과 시간표는 신고로 숨기지 않음
        if (reportRepository.countPending(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey(), key) >= hideThreshold) {
            hide(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey(), key, TimetableShareHidden.REASON_REPORT);
        }
    }

    private void hide(Long schoolId, int year, String term, String departmentKey, String hash, String reason) {
        TimetableShareHidden hidden = new TimetableShareHidden();
        hidden.setSchoolId(schoolId);
        hidden.setYear(year);
        hidden.setTerm(term);
        hidden.setDepartmentKey(departmentKey);
        hidden.setShareHash(hash);
        hidden.setReason(reason);
        hidden.setHiddenDate(LocalDateTime.now(clock));
        hiddenRepository.saveAndFlush(hidden);
        semesterRepository.hideShareGroup(hidden.getTimetableShareHiddenId(), schoolId, year, term, departmentKey, hash);
    }

    @Override
    @Transactional
    public void unhide(Long hiddenId) {
        TimetableShareHidden h = hiddenRepository.findById(hiddenId).orElseThrow(() -> new TimetableException("숨긴 시간표가 없어요.", HttpStatus.NOT_FOUND));
        reportRepository.handleGroup(h.getSchoolId(), h.getYear(), h.getTerm(), h.getDepartmentKey(), h.getShareHash());
        hiddenRepository.delete(h);                                                         // 학기 행의 숨김 표시는 DB가 NULL로
    }

    private Scope scope(Long memberNo, int year, String term) {
        Member member = memberRepository.findById(memberNo).orElseThrow(TimetableSharedServiceImpl::notFound);
        String t = term == null ? "" : term.strip().toUpperCase(Locale.ROOT);
        if (!Member.STATUS_ACTIVE.equals(member.getStatus()) || !member.isSchoolVerified() || !TimetableSemester.TERMS.contains(t)
                || SemesterCalendar.isBefore(year, t, SemesterCalendar.currentOf(LocalDate.now(clock)))) throw notFound();
        return new Scope(member, member.getSchool().getSchoolId(), year, t, DepartmentKey.of(member.getDepartment()));
    }

    private ShareGroup group(Scope scope, String key) {
        if (scope.departmentKey() == null || key == null || !KEY.matcher(key).matches()) throw notFound();
        return semesterRepository.findShareGroup(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey(), key)
                .orElseThrow(TimetableSharedServiceImpl::notFound);
    }

    // 관리자 등록분 제목 (해시 → 제목들)
    private Map<String, List<String>> titles(Scope scope) {
        return semesterRepository.findAdminTitles(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey()).stream()
                .collect(Collectors.groupingBy(r -> (String) r[0], Collectors.mapping(r -> (String) r[1], Collectors.toList())));
    }

    private List<TimetableCourse> myCourses(Scope scope) {
        return semesterRepository.findByMemberNoAndYearAndTerm(scope.member().getMemberNo(), scope.year(), scope.term())
                .map(s -> courseRepository.findAllOfSemester(s.getTimetableSemesterId())).orElse(List.of());
    }

    // 공유를 안 켰어도 내용으로 비교
    private String myHash(Scope scope) {
        return TimetableShareServiceImpl.hashOf(myCourses(scope));
    }

    private static BigDecimal credits(List<TimetableCourse> courses) {
        return courses.stream().map(TimetableCourse::getCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static List<CourseTimeDto> times(TimetableCourse c) {
        return c.getTimes().stream().map(t -> new CourseTimeDto(t.getDayOfWeek(), t.getStartTime(), t.getEndTime())).toList();
    }

    private static SharedPreviewResDto.Course preview(TimetableCourse c) {
        return new SharedPreviewResDto.Course(c.getName(), c.getProfessor(), c.getRoom(), c.getCredit(), c.isMajor(), times(c));
    }

    // 복사하는 값: 이름·교수·강의실·학점·전공·시간만 (성적·계산에서 빼기·색은 안 가져옴)
    private static CourseReqDto copy(TimetableCourse c) {
        CourseReqDto dto = new CourseReqDto();
        dto.setName(c.getName());
        dto.setProfessor(c.getProfessor());
        dto.setRoom(c.getRoom());
        dto.setCredit(c.getCredit());
        dto.setMajor(c.isMajor());
        dto.setTimes(times(c));
        return dto;
    }

    // 이유를 구분하지 않는 하나의 404
    private static TimetableException notFound() {
        return new TimetableException("없는 시간표예요.", HttpStatus.NOT_FOUND);
    }
}
