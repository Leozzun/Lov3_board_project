package web.mvc.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// U4-3: 평점(가중 평균, 셋째 자리 반올림), 취득·수강 중 학점, P/NP·F·계산 제외, 4.5/4.3
class GpaCalculatorTest {

    private static GpaCalculator.Item item(String credit, boolean major, String grade) {
        return new GpaCalculator.Item(new BigDecimal(credit), major, grade, false);
    }

    @Test
    void 가중_평균과_전공_평점() {
        GpaCalculator.Summary s = GpaCalculator.summarize(List.of(
                item("3", true, "A+"), item("3", false, "B0"), item("2", true, "C+")), GradeTable.SCALE_45);
        // (4.5×3 + 3.0×3 + 2.5×2) / 8 = 27.5 / 8 = 3.4375 → 3.44
        assertThat(s.gpa()).isEqualByComparingTo("3.44");
        // (4.5×3 + 2.5×2) / 5 = 18.5 / 5 = 3.70
        assertThat(s.majorGpa()).isEqualByComparingTo("3.70");
        assertThat(s.earnedCredits()).isEqualByComparingTo("8");
    }

    @Test
    void 셋째_자리에서_반올림() {
        // (4.0×3 + 3.5×1) / 4 = 3.875 → 3.88, (4.5×1 + 3.0×3) / 4 = 3.375 → 3.38
        assertThat(GpaCalculator.summarize(List.of(item("3", false, "A0"), item("1", false, "B+")), GradeTable.SCALE_45).gpa()).isEqualByComparingTo("3.88");
        assertThat(GpaCalculator.summarize(List.of(item("1", false, "A+"), item("3", false, "B0")), GradeTable.SCALE_45).gpa()).isEqualByComparingTo("3.38");
        // 경계: (4.0×4.5 + 3.5×5.5) / 10 = 3.725 → 3.73
        assertThat(GpaCalculator.summarize(List.of(item("4.5", false, "A0"), item("5.5", false, "B+")), GradeTable.SCALE_45).gpa()).isEqualByComparingTo("3.73");
    }

    @Test
    void PNP_F_성적없음_계산제외() {
        GpaCalculator.Summary s = GpaCalculator.summarize(List.of(
                item("3", false, "A0"),
                item("2", false, "P"),        // 평점 X, 취득 O
                item("1", false, "NP"),       // 평점 X, 취득 X
                item("3", false, "F"),        // 평점 0점, 취득 X
                item("3", false, null),       // 수강 중
                new GpaCalculator.Item(new BigDecimal("3"), false, "D0", true)), GradeTable.SCALE_45);   // 계산 제외
        // (4.0×3 + 0×3) / 6 = 2.00
        assertThat(s.gpa()).isEqualByComparingTo("2.00");
        assertThat(s.gpaCredits()).isEqualByComparingTo("6");
        assertThat(s.earnedCredits()).isEqualByComparingTo("5");
        assertThat(s.inProgressCredits()).isEqualByComparingTo("3");
        assertThat(s.majorGpa()).isNull();
    }

    @Test
    void 성적이_없으면_평점_없음_학점0은_영향없음() {
        GpaCalculator.Summary empty = GpaCalculator.summarize(List.of(item("3", false, null), item("2", false, "P")), GradeTable.SCALE_45);
        assertThat(empty.gpa()).isNull();
        assertThat(GpaCalculator.summarize(List.of(item("3", false, "B+"), item("0", false, "F")), GradeTable.SCALE_45).gpa()).isEqualByComparingTo("3.50");
    }

    @Test
    void 만점표_43() {
        // (3.7×3 + 2.7×3) / 6 = 3.20
        assertThat(GpaCalculator.summarize(List.of(item("3", false, "A-"), item("3", false, "B-")), GradeTable.SCALE_43).gpa()).isEqualByComparingTo("3.20");
        assertThat(GradeTable.isValid("A-", GradeTable.SCALE_45)).isFalse();
        assertThat(GradeTable.isValid("A-", GradeTable.SCALE_43)).isTrue();
        assertThat(GradeTable.lettersOf(GradeTable.SCALE_45)).containsExactly("A+", "A0", "B+", "B0", "C+", "C0", "D+", "D0", "F", "P", "NP");
    }

    @Test
    void 진행률은_내림이고_100을_넘지_않음() {
        assertThat(GpaCalculator.progressPercent(new BigDecimal("129"), 130)).isEqualTo(99);
        assertThat(GpaCalculator.progressPercent(new BigDecimal("140"), 130)).isEqualTo(100);
        assertThat(GpaCalculator.progressPercent(new BigDecimal("30"), null)).isNull();
    }
}
