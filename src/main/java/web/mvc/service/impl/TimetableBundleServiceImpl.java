package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Member;
import web.mvc.domain.TimetableCourse;
import web.mvc.domain.TimetableSemester;
import web.mvc.dto.timetable.*;
import web.mvc.exception.TimetableException;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.service.TimetableBundleService;
import web.mvc.service.TimetableCatalogService;
import web.mvc.service.TimetableService;
import web.mvc.util.CatalogCourse;
import web.mvc.util.DepartmentKey;
import web.mvc.util.SemesterCalendar;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 우리 과 시간표 목록·미리보기·가져오기 (SPEC 7-6)
 * - 볼 수 있는지는 요청마다 서버에서 다시 확인: 활동 중 + 학교 인증 + 학과 있음 + 이번 학기 이후. 학교·학과는 요청이 아니라 회원 정보에서 읽음
 *   (정지·미인증은 JWTFilter가 먼저 401·403으로 막고, 여기서도 404로 한 번 더 막음)
 * - 누구를 세고 언제 보이는지는 CatalogRule, 교수·강의실·학점 채우기는 CatalogCourse. 둘 다 보는 사람 것은 빼고 봄
 * - 정렬: 관리자 등록분(제목순) → 과목 이름순. 쓰는 사람 수가 드러나는 순서는 쓰지 않음
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TimetableBundleServiceImpl implements TimetableBundleService {

    static final int MAX_LIST = 100;
    static final String MERGE = "MERGE";
    static final String REPLACE = "REPLACE";
    private static final Pattern KEY = Pattern.compile("[0-9a-f]{64}");

    private final TimetableSemesterRepository semesterRepository;
    private final TimetableCourseRepository courseRepository;
    private final MemberRepository memberRepository;
    private final TimetableService timetableService;
    private final TimetableCatalogService timetableCatalogService;
    private final Clock clock;

    // 보는 사람의 범위: 학교·학기·학과 비교값(학과가 없으면 null)
    private record Scope(Member member, Long schoolId, int year, String term, String departmentKey) {
    }

    private record Bundle(List<BundleRow> rows, List<CatalogCourse> courses) {

        boolean official() {
            return rows.stream().anyMatch(BundleRow::admin);
        }

        List<String> titles() {
            return rows.stream().filter(BundleRow::admin).map(BundleRow::title).sorted().toList();
        }
    }

    @Override
    public BundleListResDto getList(Long memberNo, int year, String term) {
        Scope scope = scope(memberNo, year, term);
        String department = scope.member().getDepartment();
        if (scope.departmentKey() == null) return new BundleListResDto(null, List.of());

        List<String> keys = semesterRepository.findVisibleBundleKeys(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey(), memberNo);
        if (keys.isEmpty()) return new BundleListResDto(department, List.of());
        List<BundleRow> rows = rows(scope, keys);
        Map<Long, List<TimetableCourse>> courses = courseRepository.findAllOfSemestersWithoutTimes(rows.stream().map(BundleRow::semesterId).toList()).stream()
                .collect(Collectors.groupingBy(c -> c.getSemester().getTimetableSemesterId()));
        String myKey = TimetableCatalogServiceImpl.hashOf(myCourses(scope));

        List<BundleListResDto.Item> items = rows.stream().collect(Collectors.groupingBy(BundleRow::key)).entrySet().stream().map(e -> {
                    Bundle b = new Bundle(e.getValue(), CatalogCourse.ofBundle(owners(e.getValue(), courses), false));
                    return new BundleListResDto.Item(e.getKey(), b.official(), b.titles(), e.getKey().equals(myKey), CatalogCourse.credits(b.courses()),
                            b.courses().stream().map(CatalogCourse::name).toList());
                }).sorted(Comparator.comparing(BundleListResDto.Item::official).reversed()
                        .thenComparing(i -> String.join("\n", i.titles())).thenComparing(i -> String.join("\n", i.courseNames())).thenComparing(BundleListResDto.Item::key))
                .limit(MAX_LIST).toList();
        return new BundleListResDto(department, items);
    }

    @Override
    public BundlePreviewResDto getPreview(Long memberNo, int year, String term, String key) {
        Scope scope = scope(memberNo, year, term);
        Bundle bundle = bundle(scope, key);
        List<TimetableCourse> my = myCourses(scope);
        return new BundlePreviewResDto(key, bundle.official(), bundle.titles(), key.equals(TimetableCatalogServiceImpl.hashOf(my)), CatalogCourse.credits(bundle.courses()),
                bundle.courses().stream().map(c -> new BundlePreviewResDto.Course(c.name(), c.professor(), c.room(), c.credit(), c.times())).toList(),
                new BundlePreviewResDto.Replace(my.size(), (int) my.stream().filter(c -> c.getGrade() != null).count()));
    }

    // 회원 행을 먼저 잠그고 묶음을 다시 찾아 복사 (그 사이 2명 아래로 줄거나 숨겨지면 404)
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportResDto importTo(Long memberNo, int year, String term, String key, ImportReqDto dto) {
        timetableCatalogService.lock(memberNo);
        Scope scope = scope(memberNo, year, term);
        Bundle bundle = bundle(scope, key);
        String mode = dto.getMode() == null ? "" : dto.getMode().strip().toUpperCase(Locale.ROOT);
        if (!MERGE.equals(mode) && !REPLACE.equals(mode)) throw new TimetableException("합치기나 덮어쓰기를 골라 주세요.");
        if (REPLACE.equals(mode) && (dto.getExpectedCourses() == null || dto.getExpectedGrades() == null)) {
            throw new TimetableException("지워질 과목을 먼저 확인해 주세요.");
        }
        if (key.equals(TimetableCatalogServiceImpl.hashOf(myCourses(scope)))) throw new TimetableException("지금 내 시간표와 같아요.", HttpStatus.CONFLICT);

        List<CourseReqDto> copies = bundle.courses().stream().map(TimetableBundleServiceImpl::copy).toList();
        return MERGE.equals(mode) ? timetableService.mergeCatalog(memberNo, scope.year(), scope.term(), copies)
                : timetableService.replaceWithCatalog(memberNo, scope.year(), scope.term(), copies, dto.getExpectedCourses(), dto.getExpectedGrades());
    }

    private Scope scope(Long memberNo, int year, String term) {
        Member member = memberRepository.findById(memberNo).orElseThrow(TimetableBundleServiceImpl::notFound);
        String t = term == null ? "" : term.strip().toUpperCase(Locale.ROOT);
        if (!Member.STATUS_ACTIVE.equals(member.getStatus()) || !member.isSchoolVerified() || !TimetableSemester.TERMS.contains(t)
                || SemesterCalendar.isBefore(year, t, SemesterCalendar.currentOf(LocalDate.now(clock)))) throw notFound();
        return new Scope(member, member.getSchool().getSchoolId(), year, t, DepartmentKey.of(member.getDepartment()));
    }

    // 볼 수 있는 묶음 하나. 읽는 사이 누가 빠지거나 내용을 바꿨으면 404
    private Bundle bundle(Scope scope, String key) {
        if (scope.departmentKey() == null || key == null || !KEY.matcher(key).matches()) throw notFound();
        if (semesterRepository.findVisibleBundleKey(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey(), scope.member().getMemberNo(), key).isEmpty()) throw notFound();
        List<BundleRow> found = rows(scope, List.of(key));
        Map<Long, List<TimetableCourse>> courses = courseRepository.findAllOfSemesters(found.stream().map(BundleRow::semesterId).toList()).stream()
                .collect(Collectors.groupingBy(c -> c.getSemester().getTimetableSemesterId()));
        List<BundleRow> rows = found.stream().filter(r -> key.equals(TimetableCatalogServiceImpl.hashOf(courses.getOrDefault(r.semesterId(), List.of())))).toList();
        if (rows.size() < CatalogCourse.MIN_MEMBERS && rows.stream().noneMatch(BundleRow::admin)) throw notFound();
        return new Bundle(rows, CatalogCourse.ofBundle(owners(rows, courses), true));
    }

    private List<BundleRow> rows(Scope scope, List<String> keys) {
        return semesterRepository.findBundleRows(scope.schoolId(), scope.year(), scope.term(), scope.departmentKey(), scope.member().getMemberNo(), keys);
    }

    private static List<CatalogCourse.Owner> owners(List<BundleRow> rows, Map<Long, List<TimetableCourse>> courses) {
        return rows.stream().map(r -> new CatalogCourse.Owner(r.admin(), courses.getOrDefault(r.semesterId(), List.of()))).toList();
    }

    private List<TimetableCourse> myCourses(Scope scope) {
        return semesterRepository.findByMemberNoAndYearAndTerm(scope.member().getMemberNo(), scope.year(), scope.term())
                .map(s -> courseRepository.findAllOfSemester(s.getTimetableSemesterId())).orElse(List.of());
    }

    // 넣는 값: 이름·시간 + 2명 이상 같은 교수·강의실·학점. 전공·성적·색은 안 가져옴. 학점을 모르면 직접 입력과 같은 기본값(3학점)
    private static CourseReqDto copy(CatalogCourse c) {
        CourseReqDto dto = new CourseReqDto();
        dto.setName(c.name());
        dto.setProfessor(c.professor());
        dto.setRoom(c.room());
        dto.setCredit(c.credit());
        dto.setTimes(c.times());
        return dto;
    }

    // 이유를 구분하지 않는 하나의 404
    private static TimetableException notFound() {
        return new TimetableException("없는 시간표예요.", HttpStatus.NOT_FOUND);
    }
}
