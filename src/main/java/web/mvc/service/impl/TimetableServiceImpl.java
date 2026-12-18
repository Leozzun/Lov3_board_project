package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.TimetableCourse;
import web.mvc.domain.TimetableCourseTime;
import web.mvc.domain.TimetableSemester;
import web.mvc.dto.home.TodayTimetableResDto;
import web.mvc.dto.timetable.*;
import web.mvc.exception.TimetableException;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.service.FreeTimeService;
import web.mvc.service.TimetableService;
import web.mvc.service.TimetableCatalogService;
import web.mvc.util.SemesterCalendar;
import web.mvc.util.TimetableOverlap;
import web.mvc.util.TimetableShareHash;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * 시간표 (U4-1, SPEC 7-1·7-5)
 * - 학기는 첫 과목을 넣을 때 만들어짐. 회원·연도·학기마다 1개
 * - 과목 시간대는 요일 1~7, 5분 단위, 시작 < 끝. 시간대 없는 과목도 됨
 * - 시간이 겹쳐도 저장하고 겹치는 과목 번호만 알려줌 (화면 경고)
 * - 과목 검사(apply)는 AI 미리보기 저장(addCourses, U4-4)에서도 같이 씀
 * - 과목을 바꾸는 메서드는 회원 행을 먼저 잠그고(READ COMMITTED) 끝에 과목 목록 표시를 다시 계산 (U4-6, TimetableCatalogService)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class TimetableServiceImpl implements TimetableService {

    static final int MIN_YEAR = 2000;
    static final int MAX_YEAR = 2100;
    static final int MAX_COURSES = 30;           // 학기당
    static final int MAX_TIMES = 7;              // 과목당
    static final int NAME_MAX = 50;
    static final int TEXT_MAX = 30;              // 교수·강의실
    static final int COLOR_COUNT = 10;           // 화면 팔레트 수
    static final BigDecimal DEFAULT_CREDIT = new BigDecimal("3.0");
    static final BigDecimal MAX_CREDIT = BigDecimal.TEN;
    static final BigDecimal HALF = new BigDecimal("0.5");
    static final Set<String> SOURCES = Set.of(TimetableCourse.SOURCE_MANUAL, TimetableCourse.SOURCE_AI_TEXT, TimetableCourse.SOURCE_AI_IMAGE, TimetableCourse.SOURCE_CATALOG);
    static final Set<String> SINGLE_SOURCES = Set.of(TimetableCourse.SOURCE_MANUAL, TimetableCourse.SOURCE_CATALOG);      // 하나씩 추가

    private final TimetableSemesterRepository semesterRepository;
    private final TimetableCourseRepository courseRepository;
    private final FreeTimeService freeTimeService;
    private final TimetableCatalogService timetableCatalogService;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public SemesterListResDto getSemesters(Long memberNo) {
        SemesterCalendar.YearTerm current = SemesterCalendar.currentOf(LocalDate.now(clock));
        List<SemesterListResDto.Item> items = semesterRepository.findWithCourseCount(memberNo).stream()
                .map(row -> {
                    TimetableSemester s = (TimetableSemester) row[0];
                    return new SemesterListResDto.Item(s.getYear(), s.getTerm(), (Long) row[1]);
                })
                .sorted(Comparator.comparingInt(SemesterListResDto.Item::getYear).reversed()
                        .thenComparing(i -> -TimetableSemester.TERMS.indexOf(i.getTerm())))
                .toList();
        return new SemesterListResDto(current.year(), current.term(), items);
    }

    @Override
    @Transactional(readOnly = true)
    public SemesterResDto getSemester(Long memberNo, int year, String term) {
        String t = checkYearTerm(year, term);
        return semesterRepository.findByMemberNoAndYearAndTerm(memberNo, year, t)
                .map(s -> new SemesterResDto(year, t, withOverlaps(courseRepository.findAllOfSemester(s.getTimetableSemesterId()))))
                .orElseGet(() -> new SemesterResDto(year, t, List.of()));
    }

    @Override
    @Transactional(readOnly = true)
    public TodayTimetableResDto getToday(Long memberNo, LocalDate date) {
        SemesterCalendar.YearTerm yt = freeTimeService.termOf(date);
        int day = date.getDayOfWeek().getValue();
        Optional<TimetableSemester> semester = semesterRepository.findByMemberNoAndYearAndTerm(memberNo, yt.year(), yt.term());
        List<TimetableCourse> all = semester.map(s -> courseRepository.findAllOfSemester(s.getTimetableSemesterId())).orElse(List.of());
        List<TodayTimetableResDto.Course> courses = all.stream()
                .flatMap(c -> c.getTimes().stream()
                        .filter(t -> t.getDayOfWeek() == day)
                        .map(t -> new TodayTimetableResDto.Course(c.getTimetableCourseId(), c.getName(), c.getRoom(),
                                t.getStartTime(), t.getEndTime(), c.getColorIndex())))
                .sorted(Comparator.comparing(TodayTimetableResDto.Course::startTime).thenComparing(TodayTimetableResDto.Course::courseId))
                .toList();
        // 주간표용 전체 과목: 자르지 않음 (시간 없는 온라인 과목도 times 빈 목록으로 포함)
        List<TodayTimetableResDto.WeekCourse> week = all.stream()
                .map(c -> new TodayTimetableResDto.WeekCourse(c.getTimetableCourseId(), c.getName(), c.getRoom(), c.getColorIndex(),
                        c.getTimes().stream().map(t -> new TodayTimetableResDto.Time(t.getDayOfWeek(), t.getStartTime(), t.getEndTime())).toList()))
                .toList();
        return new TodayTimetableResDto(date, day, yt.year(), yt.term(), semester.isPresent(), courses, week);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CourseResDto addCourse(Long memberNo, int year, String term, CourseReqDto dto) {
        String t = checkYearTerm(year, term);
        String source = checkSource(dto.getSource(), SINGLE_SOURCES);
        timetableCatalogService.lock(memberNo);
        TimetableSemester semester = semesterOf(memberNo, year, t);
        List<TimetableCourse> existing = courseRepository.findAllOfSemester(semester.getTimetableSemesterId());
        if (existing.size() >= MAX_COURSES) {
            throw new TimetableException("한 학기에 과목은 " + MAX_COURSES + "개까지 넣을 수 있어요.");
        }

        TimetableCourse course = new TimetableCourse();
        course.setSemester(semester);
        course.setSource(source);
        course.setColorIndex(dto.getColorIndex() != null ? checkColor(dto.getColorIndex()) : nextColor(existing));
        LocalDateTime now = LocalDateTime.now(clock);
        course.setRegDate(now);
        apply(course, dto, now);
        courseRepository.save(course);
        timetableCatalogService.refresh(semester);

        return responseOf(course, semester);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SemesterResDto addCourses(Long memberNo, int year, String term, String source, List<CourseReqDto> dtos) {
        String t = checkYearTerm(year, term);
        String src = checkSource(source, SOURCES);
        if (dtos == null || dtos.isEmpty()) throw new TimetableException("저장할 과목이 없어요.");

        timetableCatalogService.lock(memberNo);
        TimetableSemester semester = semesterOf(memberNo, year, t);
        List<TimetableCourse> existing = courseRepository.findAllOfSemester(semester.getTimetableSemesterId());
        if (existing.size() + dtos.size() > MAX_COURSES) {
            throw new TimetableException("한 학기에 과목은 " + MAX_COURSES + "개까지 넣을 수 있어요. (지금 " + existing.size() + "개, 저장하려는 " + dtos.size() + "개)");
        }
        List<TimetableCourse> all = new ArrayList<>(existing);
        LocalDateTime now = LocalDateTime.now(clock);
        for (int i = 0; i < dtos.size(); i++) {
            CourseReqDto dto = dtos.get(i);
            TimetableCourse course = new TimetableCourse();
            course.setSemester(semester);
            course.setSource(src);
            course.setRegDate(now);
            try {
                if (dto == null) throw new TimetableException("과목 내용이 없어요.");
                course.setColorIndex(dto.getColorIndex() != null ? checkColor(dto.getColorIndex()) : nextColor(all));
                apply(course, dto, now);
            } catch (TimetableException e) {
                throw new TimetableException((i + 1) + "번째 과목: " + e.getMessage(), e.getStatus());   // 트랜잭션 롤백 → 하나도 저장 안 됨
            }
            all.add(course);
            courseRepository.save(course);
        }
        timetableCatalogService.refresh(semester);
        return new SemesterResDto(year, t, withOverlaps(courseRepository.findAllOfSemester(semester.getTimetableSemesterId())));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CourseResDto updateCourse(Long memberNo, Long courseId, CourseReqDto dto) {
        timetableCatalogService.lock(memberNo);
        TimetableCourse course = mine(memberNo, courseId);
        if (dto.getColorIndex() != null) course.setColorIndex(checkColor(dto.getColorIndex()));
        apply(course, dto, LocalDateTime.now(clock));
        courseRepository.flush();
        timetableCatalogService.refresh(course.getSemester());
        return responseOf(course, course.getSemester());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteCourse(Long memberNo, Long courseId) {
        timetableCatalogService.lock(memberNo);
        TimetableCourse course = mine(memberNo, courseId);
        courseRepository.delete(course);
        courseRepository.flush();
        timetableCatalogService.refresh(course.getSemester());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteSemester(Long memberNo, int year, String term) {
        String t = checkYearTerm(year, term);
        timetableCatalogService.lock(memberNo);
        TimetableSemester semester = semesterRepository.findByMemberNoAndYearAndTerm(memberNo, year, t)
                .orElseThrow(() -> new TimetableException("없는 학기예요.", HttpStatus.NOT_FOUND));
        courseRepository.deleteAll(courseRepository.findAllOfSemester(semester.getTimetableSemesterId()));
        semesterRepository.delete(semester);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportResDto mergeCatalog(Long memberNo, int year, String term, List<CourseReqDto> dtos) {
        String t = checkYearTerm(year, term);
        timetableCatalogService.lock(memberNo);
        TimetableSemester semester = semesterOf(memberNo, year, t);
        List<TimetableCourse> existing = courseRepository.findAllOfSemester(semester.getTimetableSemesterId());
        Set<String> names = new HashSet<>();
        existing.forEach(c -> names.add(TimetableShareHash.normalize(c.getName())));
        Map<Boolean, List<CourseReqDto>> bySame = new HashMap<>(Map.of(true, new ArrayList<>(), false, new ArrayList<>()));
        dtos.forEach(d -> bySame.get(names.contains(TimetableShareHash.normalize(d.getName()))).add(d));
        List<CourseReqDto> toAdd = bySame.get(false);
        if (existing.size() + toAdd.size() > MAX_COURSES) {
            throw new TimetableException("한 학기에 과목은 " + MAX_COURSES + "개까지 넣을 수 있어요. (지금 " + existing.size() + "개, 가져올 " + toAdd.size() + "개)");
        }
        List<TimetableCourse> added = addCatalog(semester, existing, toAdd);
        return importResult(semester, existing, added, bySame.get(true).stream().map(CourseReqDto::getName).toList(), creditUnknown(toAdd), 0, 0);
    }

    // 학기 행은 지우지 않고 과목만 바꿈
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportResDto replaceWithCatalog(Long memberNo, int year, String term, List<CourseReqDto> dtos, int expectedCourses, int expectedGrades) {
        String t = checkYearTerm(year, term);
        timetableCatalogService.lock(memberNo);
        TimetableSemester semester = semesterOf(memberNo, year, t);
        List<TimetableCourse> existing = courseRepository.lockAllOfSemester(semester.getTimetableSemesterId());   // 성적 저장은 회원 행을 안 잠그므로 과목 행도 잠금
        int grades = (int) courseRepository.countGrades(semester.getTimetableSemesterId());          // 잠근 뒤 DB 값으로 (앞에서 읽어 둔 과목은 옛 성적일 수 있음)
        if (existing.size() != expectedCourses || grades != expectedGrades) {
            throw new TimetableException("그 사이 내 시간표가 바뀌었어요. 지워질 과목을 다시 확인해 주세요.", HttpStatus.CONFLICT);
        }
        courseRepository.deleteAll(existing);
        courseRepository.flush();
        List<TimetableCourse> added = addCatalog(semester, List.of(), dtos);
        return importResult(semester, List.of(), added, List.of(), creditUnknown(dtos), existing.size(), grades);
    }

    // 학점이 없어서 기본값(DEFAULT_CREDIT)으로 들어간 과목 이름
    private static List<String> creditUnknown(List<CourseReqDto> dtos) {
        return dtos.stream().filter(d -> d.getCredit() == null).map(d -> d.getName().strip()).toList();
    }

    private List<TimetableCourse> addCatalog(TimetableSemester semester, List<TimetableCourse> existing, List<CourseReqDto> dtos) {
        List<TimetableCourse> all = new ArrayList<>(existing);
        List<TimetableCourse> added = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now(clock);
        for (CourseReqDto dto : dtos) {
            TimetableCourse course = new TimetableCourse();
            course.setSemester(semester);
            course.setSource(TimetableCourse.SOURCE_CATALOG);
            course.setColorIndex(nextColor(all));
            course.setRegDate(now);
            apply(course, dto, now);
            all.add(course);
            added.add(courseRepository.save(course));
        }
        timetableCatalogService.refresh(semester);
        return added;
    }

    private ImportResDto importResult(TimetableSemester semester, List<TimetableCourse> existing, List<TimetableCourse> added, List<String> skipped, List<String> creditUnknown, int removedCourses, int removedGrades) {
        List<CourseResDto> courses = withOverlaps(courseRepository.findAllOfSemester(semester.getTimetableSemesterId()));
        Map<Long, String> existingNames = new HashMap<>();
        existing.forEach(c -> existingNames.put(c.getTimetableCourseId(), c.getName()));
        Set<Long> addedIds = new HashSet<>();
        added.forEach(c -> addedIds.add(c.getTimetableCourseId()));
        List<ImportResDto.Overlap> overlaps = courses.stream().filter(c -> addedIds.contains(c.getCourseId()))
                .flatMap(c -> c.getOverlapWith().stream().filter(existingNames::containsKey).map(id -> new ImportResDto.Overlap(c.getName(), existingNames.get(id))))
                .toList();
        return new ImportResDto(added.size(), skipped, creditUnknown, removedCourses, removedGrades, overlaps,
                new SemesterResDto(semester.getYear(), semester.getTerm(), courses));
    }

    @Override
    public void onWithdraw(Long memberNo) {
        timetableCatalogService.lock(memberNo);
        semesterRepository.deleteByMemberNo(memberNo);
        timetableCatalogService.onWithdraw(memberNo);
    }

    // 입력값 검사 후 과목에 반영 (시간대는 통째로 교체). 관리자 등록(AdminTimetableServiceImpl)도 씀
    static void apply(TimetableCourse course, CourseReqDto dto, LocalDateTime now) {
        course.setName(required(dto.getName(), NAME_MAX, "과목 이름"));
        course.setProfessor(optional(dto.getProfessor(), TEXT_MAX, "교수"));
        course.setRoom(optional(dto.getRoom(), TEXT_MAX, "강의실"));
        course.setCredit(checkCredit(dto.getCredit()));
        course.setMajor(Boolean.TRUE.equals(dto.getMajor()));
        course.setModDate(now);

        List<CourseTimeDto> times = dto.getTimes() == null ? List.of() : dto.getTimes();
        if (times.size() > MAX_TIMES) {
            throw new TimetableException("시간은 과목마다 " + MAX_TIMES + "개까지 넣을 수 있어요.");
        }
        course.getTimes().clear();
        for (CourseTimeDto t : times) {
            checkTime(t);
            TimetableCourseTime time = new TimetableCourseTime();
            time.setCourse(course);
            time.setDayOfWeek(t.getDayOfWeek());
            time.setStartTime(t.getStartTime());
            time.setEndTime(t.getEndTime());
            course.getTimes().add(time);
        }
    }

    private static void checkTime(CourseTimeDto t) {
        if (t == null || t.getDayOfWeek() == null || t.getDayOfWeek() < 1 || t.getDayOfWeek() > 7) {
            throw new TimetableException("요일을 골라 주세요.");
        }
        LocalTime start = t.getStartTime();
        LocalTime end = t.getEndTime();
        if (start == null || end == null) {
            throw new TimetableException("시작·끝 시각을 넣어 주세요.");
        }
        if (!fiveMinutes(start) || !fiveMinutes(end)) {
            throw new TimetableException("시각은 5분 단위로 넣어 주세요.");
        }
        if (!start.isBefore(end)) {
            throw new TimetableException("끝 시각은 시작 시각보다 늦어야 해요.");
        }
    }

    private static boolean fiveMinutes(LocalTime time) {
        return time.getSecond() == 0 && time.getNano() == 0 && time.getMinute() % 5 == 0;
    }

    private static BigDecimal checkCredit(BigDecimal credit) {
        if (credit == null) return DEFAULT_CREDIT;
        if (credit.signum() < 0 || credit.compareTo(MAX_CREDIT) > 0 || credit.remainder(HALF).signum() != 0) {
            throw new TimetableException("학점은 0~10 사이 0.5 단위로 넣어 주세요.");
        }
        return credit.setScale(1);
    }

    private int checkColor(int color) {
        if (color < 0 || color >= COLOR_COUNT) throw new TimetableException("색상이 올바르지 않아요.");
        return color;
    }

    // 그 학기에서 아직 안 쓴 색 중 첫 번째 (다 쓰면 과목 수로 돌려 씀)
    static int nextColor(List<TimetableCourse> existing) {
        Set<Integer> used = new HashSet<>();
        existing.forEach(c -> used.add(c.getColorIndex()));
        for (int i = 0; i < COLOR_COUNT; i++) {
            if (!used.contains(i)) return i;
        }
        return existing.size() % COLOR_COUNT;
    }

    static String required(String value, int max, String label) {
        String v = value == null ? "" : value.strip();
        if (v.isEmpty()) throw new TimetableException(label + "을(를) 입력해 주세요.");
        if (v.codePointCount(0, v.length()) > max) throw new TimetableException(label + "은(는) " + max + "자 이하로 입력해 주세요.");
        return v;
    }

    private static String optional(String value, int max, String label) {
        String v = value == null ? "" : value.strip();
        if (v.isEmpty()) return null;
        if (v.codePointCount(0, v.length()) > max) throw new TimetableException(label + "은(는) " + max + "자 이하로 입력해 주세요.");
        return v;
    }

    // 넣은 방법 (없으면 직접). 화면이 보내는 값이라 통계에만 씀
    static String checkSource(String source, Set<String> allowed) {
        String src = source == null ? TimetableCourse.SOURCE_MANUAL : source.strip().toUpperCase(Locale.ROOT);
        if (!allowed.contains(src)) throw new TimetableException("저장 방식이 올바르지 않아요.");
        return src;
    }

    static String checkYearTerm(int year, String term) {
        if (year < MIN_YEAR || year > MAX_YEAR) throw new TimetableException("연도가 올바르지 않아요.");
        String t = term == null ? "" : term.strip().toUpperCase(Locale.ROOT);
        if (!TimetableSemester.TERMS.contains(t)) throw new TimetableException("학기가 올바르지 않아요.");
        return t;
    }

    // 학기 찾기, 없으면 만들기 (동시에 두 번 만들면 유니크 키에 걸림 → 다시 찾음)
    private TimetableSemester semesterOf(Long memberNo, int year, String term) {
        if (memberNo == null) throw new IllegalArgumentException("회원 번호가 없음");   // NULL은 관리자 등록분 전용 (V44)
        return semesterRepository.findByMemberNoAndYearAndTerm(memberNo, year, term).orElseGet(() -> {
            TimetableSemester s = new TimetableSemester();
            s.setMemberNo(memberNo);
            s.setYear(year);
            s.setTerm(term);
            s.setRegDate(LocalDateTime.now(clock));
            try {
                return semesterRepository.saveAndFlush(s);
            } catch (DataIntegrityViolationException e) {
                throw new TimetableException("잠시 후 다시 시도해 주세요.", HttpStatus.CONFLICT);
            }
        });
    }

    private TimetableCourse mine(Long memberNo, Long courseId) {
        return courseRepository.findMine(courseId, memberNo)
                .orElseThrow(() -> new TimetableException("없는 과목이에요.", HttpStatus.NOT_FOUND));
    }

    // 저장한 과목 하나 + 같은 학기에서 겹치는 과목 번호
    private CourseResDto responseOf(TimetableCourse course, TimetableSemester semester) {
        List<TimetableCourse> all = courseRepository.findAllOfSemester(semester.getTimetableSemesterId());
        Map<Long, Set<Long>> overlaps = TimetableOverlap.find(slotsOf(all));
        return new CourseResDto(course, new ArrayList<>(overlaps.getOrDefault(course.getTimetableCourseId(), Set.of())));
    }

    private List<CourseResDto> withOverlaps(List<TimetableCourse> courses) {
        Map<Long, Set<Long>> overlaps = TimetableOverlap.find(slotsOf(courses));
        return courses.stream()
                .map(c -> new CourseResDto(c, new ArrayList<>(overlaps.getOrDefault(c.getTimetableCourseId(), Set.of()))))
                .toList();
    }

    private List<TimetableOverlap.Slot> slotsOf(List<TimetableCourse> courses) {
        List<TimetableOverlap.Slot> slots = new ArrayList<>();
        for (TimetableCourse c : courses) {
            for (TimetableCourseTime t : c.getTimes()) {
                slots.add(new TimetableOverlap.Slot(c.getTimetableCourseId(), t.getDayOfWeek(), t.getStartTime(), t.getEndTime()));
            }
        }
        return slots;
    }
}
