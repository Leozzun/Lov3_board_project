package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.TimetableCatalogHidden;
import web.mvc.domain.TimetableCourse;
import web.mvc.domain.TimetableSemester;
import web.mvc.dto.timetable.*;
import web.mvc.exception.TimetableException;
import web.mvc.repository.SchoolRepository;
import web.mvc.repository.TimetableCatalogHiddenRepository;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.service.AdminTimetableService;
import web.mvc.service.TimetableBundleService;
import web.mvc.service.TimetableCatalogService;
import web.mvc.service.TimetableCourseCatalogService;
import web.mvc.util.CatalogCourse;
import web.mvc.util.TimetableShareHash;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 관리자 시간표 탭 (U4-6 5단계, SPEC 7-6)
 * - 관리자 등록분은 timetable_semester(member_no NULL) + 제목. 묶음은 제목마다 한 줄, 과목 하나씩은 제목 "과목 목록"인 줄 하나에 모음
 * - 비교값은 TimetableCatalogService.refreshAdmin (개수·연락처 조건 없음 → 1개여도 바로 보임)
 * - 목록은 회원 화면과 같은 쿼리(CatalogRule)를 아무도 빼지 않고 씀. 숨김은 내용 기준(timetable_catalog_hidden)
 * - 관리자 등록분을 고치면 숨김이 항목을 따라감(carryHidden): 옛 내용이 다른 곳에 남아 있으면 옛 기록도 두고 새 내용으로 하나 더, 아니면 새 내용으로 옮김
 */
@Service
@Transactional
@RequiredArgsConstructor
public class AdminTimetableServiceImpl implements AdminTimetableService {

    static final int MAX_BUNDLE_COURSES = TimetableServiceImpl.MAX_COURSES;   // 묶음 하나 = 시간표 하나
    static final int MAX_LIST_COURSES = 300;                                  // 과목 목록 (회원 화면 최대와 같음)
    static final int TITLE_MAX = 30;                                          // share_title
    static final int DEPARTMENT_MAX = 50;                                     // share_department
    static final int SUMMARY_MAX = 200;
    static final Set<String> SOURCES = Set.of(TimetableCourse.SOURCE_MANUAL, TimetableCourse.SOURCE_AI_TEXT);
    private static final Pattern KEY = Pattern.compile("[0-9a-f]{64}");
    private static final String DAYS = "월화수목금토일";
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final TimetableSemesterRepository semesterRepository;
    private final TimetableCourseRepository courseRepository;
    private final TimetableCatalogHiddenRepository hiddenRepository;
    private final SchoolRepository schoolRepository;
    private final web.mvc.service.DepartmentKeyService departmentKeyService;
    private final TimetableCatalogService timetableCatalogService;
    private final TimetableBundleService timetableBundleService;
    private final TimetableCourseCatalogService timetableCourseCatalogService;
    private final Clock clock;

    private record Where(Long schoolId, int year, String term, String department, String departmentKey) {
    }

    // ── 보기 ──

    @Override
    @Transactional(readOnly = true)
    public AdminTimetableResDto get(Long schoolId, Integer year, String term, String department) {
        Where w = where(schoolId, year, term, department, false);
        List<String> departments = semesterRepository.findAdminDepartments(w.schoolId(), w.year(), w.term());
        List<TimetableCatalogHidden> hidden = hiddenRepository.findAllOfSemester(w.schoolId(), w.year(), w.term()).stream()
                .filter(h -> TimetableCatalogHidden.KIND_COURSE.equals(h.getKind()) || w.departmentKey() == null || w.departmentKey().equals(h.getDepartmentKey()))
                .toList();
        List<AdminTimetableResDto.Hidden> hiddenDtos = hidden.stream().map(AdminTimetableServiceImpl::toDto).toList();
        List<CatalogCourseListResDto.Course> courses = timetableCourseCatalogService.adminList(w.schoolId(), w.year(), w.term(), w.departmentKey());
        if (w.departmentKey() == null) return new AdminTimetableResDto(null, departments, List.of(), List.of(), courses, hiddenDtos);

        List<TimetableSemester> rows = semesterRepository.findAdminRows(w.schoolId(), w.year(), w.term(), w.departmentKey());
        Map<Long, List<TimetableCourse>> byRow = rows.isEmpty() ? Map.of()
                : courseRepository.findAllOfSemesters(rows.stream().map(TimetableSemester::getTimetableSemesterId).toList()).stream()
                .collect(Collectors.groupingBy(c -> c.getSemester().getTimetableSemesterId()));
        // 과목 목록 줄을 맨 위, 그다음 묶음 제목순
        List<AdminTimetableResDto.Entry> entries = rows.stream()
                .map(s -> toEntry(s, byRow.getOrDefault(s.getTimetableSemesterId(), List.of())))
                .sorted(Comparator.comparing(AdminTimetableResDto.Entry::courseList).reversed().thenComparing(AdminTimetableResDto.Entry::title))
                .toList();
        return new AdminTimetableResDto(w.department(), departments, entries,
                timetableBundleService.adminList(w.schoolId(), w.year(), w.term(), w.departmentKey()), courses, hiddenDtos);
    }

    // ── 등록·수정·삭제 ──

    @Override
    public AdminTimetableResDto.Entry create(AdminTimetableReqDto dto) {
        if (dto == null) throw new TimetableException("등록할 내용이 없어요.");
        Where w = where(dto.getSchoolId(), dto.getYear(), dto.getTerm(), dto.getDepartment(), true);
        String source = TimetableServiceImpl.checkSource(dto.getSource(), SOURCES);
        String title = dto.getTitle() == null ? "" : dto.getTitle().strip();

        if (title.isEmpty()) {
            // 과목 하나씩: 그 학과의 "과목 목록" 줄에 더함 (없으면 만듦)
            TimetableSemester row = semesterRepository.findAdminRows(w.schoolId(), w.year(), w.term(), w.departmentKey()).stream()
                    .filter(s -> TimetableSemester.TITLE_COURSES.equals(s.getShareTitle())).findFirst()
                    .orElseGet(() -> newRow(w, TimetableSemester.TITLE_COURSES));
            List<TimetableCourse> existing = courseRepository.findAllOfSemester(row.getTimetableSemesterId());
            List<AdminCourseReqDto> courses = courses(dto.getCourses(), MAX_LIST_COURSES - existing.size(), MAX_LIST_COURSES);
            Set<String> have = existing.stream().map(AdminTimetableServiceImpl::keyOf).collect(Collectors.toSet());
            save(row, existing, courses, source, have);
            return reload(row);
        }
        checkTitle(title, w, null);
        List<AdminCourseReqDto> courses = courses(dto.getCourses(), MAX_BUNDLE_COURSES, MAX_BUNDLE_COURSES);
        TimetableSemester row = newRow(w, title);
        save(row, List.of(), courses, source, null);
        return reload(row);
    }

    @Override
    public AdminTimetableResDto.Entry update(Long id, AdminTimetableReqDto dto) {
        if (dto == null) throw new TimetableException("수정할 내용이 없어요.");
        TimetableSemester row = semesterRepository.findAdminRow(id).orElseThrow(AdminTimetableServiceImpl::notFound);
        boolean courseList = TimetableSemester.TITLE_COURSES.equals(row.getShareTitle());
        String source = TimetableServiceImpl.checkSource(dto.getSource(), SOURCES);
        int max = courseList ? MAX_LIST_COURSES : MAX_BUNDLE_COURSES;
        List<AdminCourseReqDto> courses = courses(dto.getCourses(), max, max);
        if (!courseList) {
            String title = dto.getTitle() == null ? "" : dto.getTitle().strip();
            Where w = new Where(row.getShareSchoolId(), row.getYear(), row.getTerm(), row.getShareDepartment(), row.getShareDepartmentKey());
            checkTitle(title, w, row.getTimetableSemesterId());
            row.setShareTitle(title);
        }
        // 통째로 바꿈 (시간대는 과목과 같이 지워짐). 바꾸기 전 비교값은 숨김을 이어 주려고 기억
        String oldHash = row.getShareHash();
        List<TimetableCourse> old = courseRepository.findAllOfSemester(row.getTimetableSemesterId());
        Set<String> oldKeys = old.stream().map(TimetableCourse::getCourseKey).filter(Objects::nonNull).collect(Collectors.toSet());
        courseRepository.deleteAll(old);
        courseRepository.flush();
        List<TimetableCourse> saved = save(row, List.of(), courses, source, courseList ? new HashSet<>() : null);
        try {
            semesterRepository.saveAndFlush(row);
        } catch (DataIntegrityViolationException e) {
            throw duplicateTitle();
        }
        courseRepository.flush();
        carryHidden(TimetableCatalogHidden.KIND_BUNDLE, row, row.getShareDepartmentKey(), oldHash, row.getShareHash(), () -> bundleSummary(row, saved));
        for (int i = 0; i < saved.size(); i++) {
            String origin = courses.get(i).getOriginKey();
            TimetableCourse c = saved.get(i);
            if (origin != null && oldKeys.contains(origin)) carryHidden(TimetableCatalogHidden.KIND_COURSE, row, "", origin, c.getCourseKey(), () -> courseSummary(c));
        }
        return reload(row);
    }

    // 숨긴 관리자 등록분을 고쳤으면 새 내용도 숨김. 옛 내용을 다른 시간표·과목이 아직 쓰면 옛 기록은 그대로 둠
    private void carryHidden(String kind, TimetableSemester row, String departmentKey, String oldKey, String newKey, java.util.function.Supplier<String> summary) {
        if (oldKey == null || newKey == null || oldKey.equals(newKey)) return;
        Long school = row.getShareSchoolId();
        Optional<TimetableCatalogHidden> found = hiddenRepository.findOne(kind, school, row.getYear(), row.getTerm(), departmentKey, oldKey);
        if (found.isEmpty()) return;
        TimetableCatalogHidden old = found.get();
        boolean already = hiddenRepository.findOne(kind, school, row.getYear(), row.getTerm(), departmentKey, newKey).isPresent();
        boolean oldStillUsed = TimetableCatalogHidden.KIND_BUNDLE.equals(kind)
                ? semesterRepository.existsBundle(school, row.getYear(), row.getTerm(), departmentKey, oldKey)
                : courseRepository.existsCourseKey(school, row.getYear(), row.getTerm(), oldKey);
        if (already) {
            if (!oldStillUsed) hiddenRepository.delete(old);
            return;
        }
        TimetableCatalogHidden target = old;
        if (oldStillUsed) {
            target = new TimetableCatalogHidden();
            target.setKind(kind);
            target.setSchoolId(school);
            target.setYear(row.getYear());
            target.setTerm(row.getTerm());
            target.setDepartmentKey(departmentKey);
            target.setHiddenDate(old.getHiddenDate());
        }
        target.setContentKey(newKey);
        target.setKeyVersion(TimetableShareHash.VERSION);
        target.setSummary(cut(summary.get()));
        hiddenRepository.saveAndFlush(target);
    }

    private static String bundleSummary(TimetableSemester row, List<TimetableCourse> courses) {
        return row.getShareTitle() + " — " + courses.stream().map(TimetableCourse::getName).sorted().collect(Collectors.joining(", "));
    }

    private static String courseSummary(TimetableCourse c) {
        String times = timesText(CatalogCourse.times(List.of(c)));
        return times.isEmpty() ? c.getName() : c.getName() + " · " + times;
    }

    @Override
    public void delete(Long id) {
        if (semesterRepository.deleteAdminRow(id) == 0) throw notFound();
    }

    // ── 숨김 ──

    @Override
    public AdminTimetableResDto.Hidden hide(AdminCatalogHideReqDto dto) {
        if (dto == null) throw new TimetableException("숨길 것을 골라 주세요.");
        String kind = dto.getKind() == null ? "" : dto.getKind().strip().toUpperCase(Locale.ROOT);
        boolean bundle = TimetableCatalogHidden.KIND_BUNDLE.equals(kind);
        if (!bundle && !TimetableCatalogHidden.KIND_COURSE.equals(kind)) throw new TimetableException("숨길 종류가 올바르지 않아요.");
        Where w = where(dto.getSchoolId(), dto.getYear(), dto.getTerm(), dto.getDepartment(), bundle);
        String key = dto.getKey();
        if (key == null || !KEY.matcher(key).matches()) throw new TimetableException("없는 항목이에요.", HttpStatus.NOT_FOUND);
        String departmentKey = bundle ? w.departmentKey() : "";

        Optional<TimetableCatalogHidden> already = hiddenRepository.findOne(kind, w.schoolId(), w.year(), w.term(), departmentKey, key);
        if (already.isPresent()) return toDto(already.get());

        TimetableCatalogHidden h = new TimetableCatalogHidden();
        h.setKind(kind);
        h.setSchoolId(w.schoolId());
        h.setYear(w.year());
        h.setTerm(w.term());
        h.setDepartmentKey(departmentKey);
        h.setContentKey(key);
        h.setKeyVersion(TimetableShareHash.VERSION);
        h.setSummary(cut(bundle ? bundleSummary(w, key) : courseSummary(w, key)));
        h.setHiddenDate(LocalDateTime.now(clock));
        try {
            return toDto(hiddenRepository.saveAndFlush(h));
        } catch (DataIntegrityViolationException e) {
            throw new TimetableException("이미 숨겼어요. 새로고침해 주세요.", HttpStatus.CONFLICT);
        }
    }

    @Override
    public void unhide(Long hiddenId) {
        TimetableCatalogHidden h = hiddenRepository.findById(hiddenId).orElseThrow(() -> new TimetableException("이미 해제했어요.", HttpStatus.NOT_FOUND));
        hiddenRepository.delete(h);
    }

    // 지금 회원 목록에 보이는 묶음만 숨길 수 있음 (요약은 제목·과목 이름)
    private String bundleSummary(Where w, String key) {
        BundleListResDto.Item item = timetableBundleService.adminList(w.schoolId(), w.year(), w.term(), w.departmentKey()).stream()
                .filter(i -> i.key().equals(key)).findFirst()
                .orElseThrow(() -> new TimetableException("지금 목록에 없는 시간표예요. 새로고침해 주세요.", HttpStatus.NOT_FOUND));
        String names = String.join(", ", item.courseNames());
        return item.titles().isEmpty() ? names : String.join(", ", item.titles()) + " — " + names;
    }

    // 지금 회원 목록에 보이는 과목만 (2명 이상이거나 관리자 등록분). 요약은 이름·시간
    private String courseSummary(Where w, String key) {
        Map<Long, CatalogCourseRow> owners = new LinkedHashMap<>();
        for (CatalogCourseRow r : courseRepository.findCatalogRows(w.schoolId(), w.year(), w.term(), null, CatalogScope.NO_VIEWER, List.of(key))) {
            owners.putIfAbsent(r.semesterId(), r);
        }
        boolean admin = owners.values().stream().anyMatch(r -> r.memberNo() == null);
        long members = owners.values().stream().map(CatalogCourseRow::memberNo).filter(Objects::nonNull).distinct().count();
        if (!admin && members < CatalogCourse.MIN_MEMBERS) throw new TimetableException("지금 목록에 없는 과목이에요. 새로고침해 주세요.", HttpStatus.NOT_FOUND);
        CatalogCourseRow first = owners.values().iterator().next();
        List<TimetableCourse> found = courseRepository.findAllWithTimes(List.of(first.courseId()));
        String times = timesText(CatalogCourse.times(found));
        return times.isEmpty() ? first.name() : first.name() + " · " + times;
    }

    // ── 도우미 ──

    private Where where(Long schoolId, Integer year, String term, String department, boolean departmentRequired) {
        if (schoolId == null || !schoolRepository.existsById(schoolId)) throw new TimetableException("학교를 골라 주세요.");
        if (year == null) throw new TimetableException("연도가 올바르지 않아요.");
        String t = TimetableServiceImpl.checkYearTerm(year, term);
        String d = department == null ? "" : department.strip();
        if (d.codePointCount(0, d.length()) > DEPARTMENT_MAX) throw new TimetableException("학과는 " + DEPARTMENT_MAX + "자 이하로 입력해 주세요.");
        String key = departmentKeyService.keyOf(schoolId, null, d);      // 목록 학과·합치기 반영 (U4-7)
        if (departmentRequired && key == null) throw new TimetableException("학과를 입력해 주세요.");
        return new Where(schoolId, year, t, key == null ? null : d, key);
    }

    private void checkTitle(String title, Where w, Long self) {
        if (title.isEmpty()) throw new TimetableException("시간표 제목을 입력해 주세요.");
        if (title.codePointCount(0, title.length()) > TITLE_MAX) throw new TimetableException("제목은 " + TITLE_MAX + "자 이하로 입력해 주세요.");
        if (TimetableShareHash.normalize(title).equals(TimetableShareHash.normalize(TimetableSemester.TITLE_COURSES))) {
            throw new TimetableException("'" + TimetableSemester.TITLE_COURSES + "'는 제목으로 쓸 수 없어요.");
        }
        boolean taken = semesterRepository.findAdminRows(w.schoolId(), w.year(), w.term(), w.departmentKey()).stream()
                .anyMatch(s -> !s.getTimetableSemesterId().equals(self) && TimetableShareHash.normalize(s.getShareTitle()).equals(TimetableShareHash.normalize(title)));
        if (taken) throw duplicateTitle();
    }

    // max: 이번에 넣을 수 있는 수, total: 안내에 쓰는 전체 한도
    private static List<AdminCourseReqDto> courses(List<AdminCourseReqDto> courses, int max, int total) {
        if (courses == null || courses.isEmpty()) throw new TimetableException("과목을 하나 이상 넣어 주세요.");
        if (courses.size() > max) throw new TimetableException("과목은 " + total + "개까지 넣을 수 있어요.");
        return courses;
    }

    private TimetableSemester newRow(Where w, String title) {
        TimetableSemester s = new TimetableSemester();
        s.setYear(w.year());
        s.setTerm(w.term());
        s.setRegDate(LocalDateTime.now(clock));
        s.setShareSchoolId(w.schoolId());
        s.setShareDepartment(w.department());
        s.setShareDepartmentKey(w.departmentKey());
        s.setShareTitle(title);
        try {
            return semesterRepository.saveAndFlush(s);
        } catch (DataIntegrityViolationException e) {
            throw TimetableSemester.TITLE_COURSES.equals(title) ? new TimetableException("잠시 후 다시 시도해 주세요.", HttpStatus.CONFLICT) : duplicateTitle();
        }
    }

    // 입력 검사는 회원 과목과 같음. have가 있으면(과목 목록) 이름+시간이 같은 과목은 거부
    private List<TimetableCourse> save(TimetableSemester row, List<TimetableCourse> existing, List<? extends CourseReqDto> dtos, String source, Set<String> have) {
        List<TimetableCourse> added = new ArrayList<>();
        List<TimetableCourse> all = new ArrayList<>(existing);
        LocalDateTime now = LocalDateTime.now(clock);
        for (int i = 0; i < dtos.size(); i++) {
            CourseReqDto dto = dtos.get(i);
            TimetableCourse c = new TimetableCourse();
            c.setSemester(row);
            c.setSource(source);
            c.setRegDate(now);
            try {
                if (dto == null) throw new TimetableException("과목 내용이 없어요.");
                c.setColorIndex(TimetableServiceImpl.nextColor(all));
                TimetableServiceImpl.apply(c, dto, now);
                if (have != null && !have.add(keyOf(c))) throw new TimetableException("이름과 시간이 같은 과목이 이미 있어요.");
            } catch (TimetableException e) {
                throw new TimetableException((i + 1) + "번째 과목(" + (dto == null || dto.getName() == null ? "" : dto.getName().strip()) + "): " + e.getMessage(), e.getStatus());
            }
            all.add(c);
            added.add(courseRepository.save(c));
        }
        timetableCatalogService.refreshAdmin(row);
        return added;
    }

    private AdminTimetableResDto.Entry reload(TimetableSemester row) {
        courseRepository.flush();
        return toEntry(row, courseRepository.findAllOfSemester(row.getTimetableSemesterId()));
    }

    private static AdminTimetableResDto.Entry toEntry(TimetableSemester s, List<TimetableCourse> courses) {
        return new AdminTimetableResDto.Entry(s.getTimetableSemesterId(), s.getShareTitle(), TimetableSemester.TITLE_COURSES.equals(s.getShareTitle()),
                courses.stream().map(c -> new AdminTimetableResDto.Course(c.getCourseKey(), c.getName(), c.getProfessor(), c.getRoom(), c.getCredit(), CatalogCourse.times(List.of(c)))).toList());
    }

    private static AdminTimetableResDto.Hidden toDto(TimetableCatalogHidden h) {
        return new AdminTimetableResDto.Hidden(h.getTimetableCatalogHiddenId(), h.getKind(), h.getSummary(), h.getHiddenDate().toLocalDate());
    }

    private static String keyOf(TimetableCourse c) {
        return TimetableShareHash.courseKey(new TimetableShareHash.Course(c.getName(),
                c.getTimes().stream().map(t -> new TimetableShareHash.Slot(t.getDayOfWeek(), t.getStartTime(), t.getEndTime())).toList()));
    }

    static String timesText(List<CourseTimeDto> times) {
        return times.stream().map(t -> DAYS.charAt(t.getDayOfWeek() - 1) + " " + t.getStartTime().format(HM) + "~" + t.getEndTime().format(HM))
                .collect(Collectors.joining(", "));
    }

    private static String cut(String s) {
        return s.codePointCount(0, s.length()) <= SUMMARY_MAX ? s : s.substring(0, s.offsetByCodePoints(0, SUMMARY_MAX - 1)) + "…";
    }

    private static TimetableException duplicateTitle() {
        return new TimetableException("같은 학과·학기에 같은 제목이 있어요.", HttpStatus.CONFLICT);
    }

    private static TimetableException notFound() {
        return new TimetableException("없는 시간표예요.", HttpStatus.NOT_FOUND);
    }
}
