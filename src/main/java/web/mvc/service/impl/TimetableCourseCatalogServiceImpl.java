package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.TimetableCourse;
import web.mvc.dto.timetable.CatalogCourseListResDto;
import web.mvc.dto.timetable.CatalogCourseRow;
import web.mvc.dto.timetable.CourseTimeDto;
import web.mvc.exception.TimetableException;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.service.TimetableCourseCatalogService;
import web.mvc.util.CatalogCourse;
import web.mvc.util.TimetableShareHash;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

/**
 * 우리 과 과목 목록·과목 이름 자동완성 (SPEC 7-6)
 * - 누구를 세고 언제 보이는지는 CatalogRule, 교수·강의실·학점 채우기는 CatalogCourse (묶음과 같음)
 * - 정렬: 관리자 등록분 → 이름순 → 시간순. 쓰는 사람 수가 드러나는 순서는 쓰지 않음
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TimetableCourseCatalogServiceImpl implements TimetableCourseCatalogService {

    static final int MAX_LIST = 300;
    static final int MAX_SEARCH = 20;
    static final int MIN_SEARCH_LENGTH = 2;

    private static final Comparator<CatalogCourseListResDto.Course> ORDER = Comparator.comparing(CatalogCourseListResDto.Course::official).reversed()
            .thenComparing(c -> TimetableShareHash.nameKey(c.name()))
            .thenComparing(c -> c.times().isEmpty() ? 0 : c.times().get(0).getDayOfWeek() * 24 * 60 + c.times().get(0).getStartTime().toSecondOfDay() / 60)
            .thenComparing(CatalogCourseListResDto.Course::key);

    private final TimetableCourseRepository courseRepository;
    private final MemberRepository memberRepository;
    private final web.mvc.service.DepartmentKeyService departmentKeyService;
    private final Clock clock;

    @Override
    public CatalogCourseListResDto getDepartmentCourses(Long memberNo, int year, String term) {
        CatalogScope scope = scope(memberNo, year, term);
        if (scope.departmentKey() == null) return new CatalogCourseListResDto(null, List.of());
        return new CatalogCourseListResDto(scope.member().getDepartment(), find(scope.schoolId(), scope.year(), scope.term(), scope.member().getMemberNo(), scope.departmentKey(), "%", MAX_LIST));
    }

    @Override
    public CatalogCourseListResDto search(Long memberNo, int year, String term, String name) {
        CatalogScope scope = scope(memberNo, year, term);
        String query = TimetableShareHash.nameKey(name);
        String department = scope.departmentKey() == null ? null : scope.member().getDepartment();
        if (query.codePointCount(0, query.length()) < MIN_SEARCH_LENGTH) return new CatalogCourseListResDto(department, List.of());
        String pattern = "%" + query.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return new CatalogCourseListResDto(department, find(scope.schoolId(), scope.year(), scope.term(), scope.member().getMemberNo(), null, pattern, MAX_SEARCH));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogCourseListResDto.Course> adminList(Long schoolId, int year, String term, String departmentKey) {
        return find(schoolId, year, term, CatalogScope.NO_VIEWER, departmentKey, "%", MAX_LIST);
    }

    // departmentKey가 null이면 학교 전체. viewer 것은 빼고 셈
    private List<CatalogCourseListResDto.Course> find(Long schoolId, int year, String term, Long viewer, String departmentKey, String namePattern, int limit) {
        List<String> keys = courseRepository.findVisibleCourseKeys(schoolId, year, term, departmentKey, viewer, namePattern, PageRequest.ofSize(limit));
        if (keys.isEmpty()) return List.of();

        // 과목마다, 그 안에서 시간표(사람)마다 한 줄. 같은 과목을 두 번 넣은 사람도 한 표
        Map<String, Map<Long, CatalogCourseRow>> byKey = new LinkedHashMap<>();
        for (CatalogCourseRow r : courseRepository.findCatalogRows(schoolId, year, term, departmentKey, viewer, keys)) {
            byKey.computeIfAbsent(r.key(), k -> new LinkedHashMap<>()).putIfAbsent(r.semesterId(), r);
        }
        // 같은 과목이면 시간이 같으므로 시간은 하나만 읽음
        Map<String, Long> first = new HashMap<>();
        byKey.forEach((key, rows) -> first.put(key, rows.values().iterator().next().courseId()));
        Map<Long, List<CourseTimeDto>> times = new HashMap<>();
        for (TimetableCourse c : courseRepository.findAllWithTimes(first.values())) {
            times.put(c.getTimetableCourseId(), CatalogCourse.times(List.of(c)));
        }
        return byKey.entrySet().stream().map(e -> {
            Collection<CatalogCourseRow> rows = e.getValue().values();
            CatalogCourse c = CatalogCourse.ofBundle(rows.stream().map(r -> new CatalogCourse.Owner(r.memberNo() == null, List.of(course(r)))).toList(), false).get(0);
            return new CatalogCourseListResDto.Course(e.getKey(), rows.stream().anyMatch(r -> r.memberNo() == null),
                    c.name(), c.professor(), c.room(), c.credit(), times.get(first.get(e.getKey())));
        }).sorted(ORDER).toList();
    }

    private static TimetableCourse course(CatalogCourseRow r) {
        TimetableCourse c = new TimetableCourse();
        c.setName(r.name());
        c.setProfessor(r.professor());
        c.setRoom(r.room());
        c.setCredit(r.credit());
        return c;
    }

    private CatalogScope scope(Long memberNo, int year, String term) {
        return CatalogScope.of(memberRepository.findById(memberNo).orElse(null), year, term, LocalDate.now(clock), departmentKeyService::keyOf,
                () -> new TimetableException("볼 수 없는 학기예요.", HttpStatus.NOT_FOUND));
    }
}
