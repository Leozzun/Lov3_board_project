package web.mvc.dto.grade;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

// 학점 계산기 (U4-3, 나만 보기). 평점은 소수 둘째 자리, 성적이 없으면 null
@Getter @AllArgsConstructor
public class GradeResDto {

    private final BigDecimal gradeScale;
    private final Integer graduationCredit;
    private final List<String> letters;       // 지금 만점표에서 고를 수 있는 글자 (+ P, NP)
    private final Summary total;
    private final List<Semester> semesters;   // 최근 학기부터

    @Getter @AllArgsConstructor
    public static class Summary {
        private final BigDecimal gpa;
        private final BigDecimal majorGpa;
        private final BigDecimal earnedCredits;
        private final BigDecimal gpaCredits;
        private final BigDecimal inProgressCredits;
        private final Integer progressPercent;     // 졸업 목표가 없으면 null (전체 요약에만)
    }

    @Getter @AllArgsConstructor
    public static class Semester {
        private final int year;
        private final String term;
        private final Summary summary;
        private final List<Course> courses;
    }

    @Getter @AllArgsConstructor
    public static class Course {
        private final Long courseId;
        private final String name;
        private final BigDecimal credit;
        private final boolean major;
        private final String grade;
        private final boolean excludeFromGpa;
        private final List<Retake> earlierSameName;   // 이전 학기 같은 이름 과목 중 아직 계산에 들어가는 것 (재수강 안내용)
    }

    @Getter @AllArgsConstructor
    public static class Retake {
        private final Long courseId;
        private final int year;
        private final String term;
        private final String grade;
    }
}
