package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.GradeSetting;
import web.mvc.domain.TimetableCourse;
import web.mvc.domain.TimetableSemester;
import web.mvc.dto.grade.CourseGradeReqDto;
import web.mvc.dto.grade.GradeResDto;
import web.mvc.dto.grade.GradeSettingReqDto;
import web.mvc.exception.TimetableException;
import web.mvc.repository.GradeSettingRepository;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.service.GradeService;
import web.mvc.util.GpaCalculator;
import web.mvc.util.GradeTable;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 학점 계산기 (U4-3, SPEC 7-4·7-5)
 * - 과목은 시간표 과목 그대로 (이전 학기 과목은 시간 없이 추가), 성적 글자만 저장하고 점수는 볼 때 만점표로 계산
 * - 만점 기본 4.5, 4.3 선택 가능. 4.3에만 있는 글자가 남아 있으면 4.5로 못 바꿈 (고칠 과목 목록 안내)
 * - 재수강: 자동으로 빼지 않고, 이전 학기 같은 이름 과목을 알려 주기만 함 (사용자가 "계산에서 빼기")
 */
@Service
@RequiredArgsConstructor
@Transactional
public class GradeServiceImpl implements GradeService {

    static final int GRADUATION_MAX = 300;

    private final TimetableCourseRepository courseRepository;
    private final GradeSettingRepository settingRepository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public GradeResDto getGrades(Long memberNo) {
        return build(memberNo, setting(memberNo));
    }

    @Override
    public GradeResDto updateSetting(Long memberNo, GradeSettingReqDto dto) {
        BigDecimal scale = dto.getGradeScale() == null ? GradeTable.SCALE_45 : dto.getGradeScale();
        if (!GradeTable.isScale(scale)) throw new TimetableException("만점은 4.5 또는 4.3이에요.");
        Integer graduation = dto.getGraduationCredit();
        if (graduation != null && (graduation < 1 || graduation > GRADUATION_MAX)) {
            throw new TimetableException("졸업 목표 학점은 1~" + GRADUATION_MAX + " 사이로 넣어 주세요.");
        }
        // 바꾸려는 만점표에 없는 성적이 남아 있으면 막음 (예: 4.3의 A-가 있는데 4.5로)
        List<String> invalid = courseRepository.findAllOfMember(memberNo).stream()
                .filter(c -> c.getGrade() != null && !GradeTable.isValid(c.getGrade(), scale))
                .map(c -> c.getName() + "(" + c.getSemester().getYear() + " " + termLabel(c.getSemester().getTerm()) + " " + c.getGrade() + ")")
                .toList();
        if (!invalid.isEmpty()) {
            throw new TimetableException(scale.stripTrailingZeros().toPlainString() + " 만점표에 없는 성적이 있어요. 먼저 고쳐 주세요: " + String.join(", ", invalid));
        }

        GradeSetting setting = settingRepository.findById(memberNo).orElseGet(() -> {
            GradeSetting s = new GradeSetting();
            s.setMemberNo(memberNo);
            return s;
        });
        setting.setGradeScale(scale.setScale(1));
        setting.setGraduationCredit(graduation);
        setting.setModDate(LocalDateTime.now(clock));
        settingRepository.save(setting);
        return build(memberNo, setting);
    }

    @Override
    public GradeResDto updateCourseGrade(Long memberNo, Long courseId, CourseGradeReqDto dto) {
        TimetableCourse course = courseRepository.findMine(courseId, memberNo)
                .orElseThrow(() -> new TimetableException("없는 과목이에요.", HttpStatus.NOT_FOUND));
        GradeSetting setting = setting(memberNo);
        String grade = dto.getGrade() == null || dto.getGrade().isBlank() ? null : dto.getGrade().strip().toUpperCase(Locale.ROOT);
        if (grade != null && !GradeTable.isValid(grade, setting.getGradeScale())) {
            throw new TimetableException("성적이 올바르지 않아요. (" + setting.getGradeScale().stripTrailingZeros().toPlainString() + " 만점표의 글자 또는 P·NP)");
        }
        course.setGrade(grade);
        course.setExcludeFromGpa(Boolean.TRUE.equals(dto.getExcludeFromGpa()));
        course.setModDate(LocalDateTime.now(clock));
        courseRepository.flush();
        return build(memberNo, setting);
    }

    @Override
    public void onWithdraw(Long memberNo) {
        settingRepository.findById(memberNo).ifPresent(settingRepository::delete);
    }

    // 설정이 없으면 기본값 (저장하지 않음)
    private GradeSetting setting(Long memberNo) {
        return settingRepository.findById(memberNo).orElseGet(() -> {
            GradeSetting s = new GradeSetting();
            s.setMemberNo(memberNo);
            s.setGradeScale(GradeTable.SCALE_45);
            return s;
        });
    }

    private GradeResDto build(Long memberNo, GradeSetting setting) {
        BigDecimal scale = setting.getGradeScale();
        List<TimetableCourse> courses = courseRepository.findAllOfMember(memberNo);

        // 학기 묶음 (최근 학기부터)
        Comparator<TimetableSemester> order = Comparator.comparingInt(TimetableSemester::getYear)
                .thenComparingInt(s -> TimetableSemester.TERMS.indexOf(s.getTerm()));
        Map<Long, List<TimetableCourse>> bySemester = courses.stream()
                .collect(Collectors.groupingBy(c -> c.getSemester().getTimetableSemesterId(), LinkedHashMap::new, Collectors.toList()));
        List<TimetableSemester> semesters = courses.stream().map(TimetableCourse::getSemester).distinct()
                .sorted(order.reversed()).toList();

        List<GradeResDto.Semester> semesterDtos = new ArrayList<>();
        for (TimetableSemester s : semesters) {
            List<TimetableCourse> list = bySemester.get(s.getTimetableSemesterId());
            GpaCalculator.Summary sum = GpaCalculator.summarize(items(list), scale);
            List<GradeResDto.Course> courseDtos = list.stream()
                    .map(c -> new GradeResDto.Course(c.getTimetableCourseId(), c.getName(), c.getCredit(), c.isMajor(), c.getGrade(),
                            c.isExcludeFromGpa(), earlierSameName(c, courses, order)))
                    .toList();
            semesterDtos.add(new GradeResDto.Semester(s.getYear(), s.getTerm(), summary(sum, null), courseDtos));
        }

        GpaCalculator.Summary total = GpaCalculator.summarize(items(courses), scale);
        return new GradeResDto(scale, setting.getGraduationCredit(), GradeTable.lettersOf(scale),
                summary(total, GpaCalculator.progressPercent(total.earnedCredits(), setting.getGraduationCredit())), semesterDtos);
    }

    // 이전 학기에 같은 이름(앞뒤 공백·대소문자 무시) 과목이 있고 아직 계산에 들어가면 재수강 안내
    private List<GradeResDto.Retake> earlierSameName(TimetableCourse course, List<TimetableCourse> all, Comparator<TimetableSemester> order) {
        String name = normalize(course.getName());
        return all.stream()
                .filter(o -> !o.getTimetableCourseId().equals(course.getTimetableCourseId()))
                .filter(o -> !o.isExcludeFromGpa())
                .filter(o -> normalize(o.getName()).equals(name))
                .filter(o -> order.compare(o.getSemester(), course.getSemester()) < 0)
                .map(o -> new GradeResDto.Retake(o.getTimetableCourseId(), o.getSemester().getYear(), o.getSemester().getTerm(), o.getGrade()))
                .toList();
    }

    private static String normalize(String name) {
        return name.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static List<GpaCalculator.Item> items(List<TimetableCourse> courses) {
        return courses.stream().map(c -> new GpaCalculator.Item(c.getCredit(), c.isMajor(), c.getGrade(), c.isExcludeFromGpa())).toList();
    }

    private static GradeResDto.Summary summary(GpaCalculator.Summary s, Integer progress) {
        return new GradeResDto.Summary(s.gpa(), s.majorGpa(), s.earnedCredits(), s.gpaCredits(), s.inProgressCredits(), progress);
    }

    private static String termLabel(String term) {
        return switch (term) {
            case TimetableSemester.TERM_SPRING -> "1학기";
            case TimetableSemester.TERM_SUMMER -> "여름 계절";
            case TimetableSemester.TERM_FALL -> "2학기";
            default -> "겨울 계절";
        };
    }
}
