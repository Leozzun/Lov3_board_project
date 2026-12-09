package web.mvc.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 평점·취득 학점 계산 (순수 함수, U4-3, SPEC 7-4·7-5)
 * - 평점 = Σ(점수 × 학점) ÷ Σ(학점), 글자 성적(F 포함)이 있고 계산 제외가 아닌 과목만. 소수 셋째 자리에서 반올림 → 둘째 자리 (3.725 → 3.73)
 * - 취득 학점: 성적이 있고 F·NP가 아닌 과목 (P 포함), 계산 제외는 빼고
 * - 수강 중 학점: 성적이 없는 과목 (계산 제외는 빼고)
 * - 평점에 넣을 과목이 없으면 평점은 null (화면 "-")
 */
public final class GpaCalculator {

    private GpaCalculator() {
    }

    public record Item(BigDecimal credit, boolean major, String grade, boolean excluded) {
    }

    public record Summary(BigDecimal gpa, BigDecimal majorGpa, BigDecimal earnedCredits, BigDecimal gpaCredits, BigDecimal inProgressCredits) {
    }

    public static Summary summarize(List<Item> items, BigDecimal scale) {
        BigDecimal points = BigDecimal.ZERO, gpaCredits = BigDecimal.ZERO;
        BigDecimal majorPoints = BigDecimal.ZERO, majorCredits = BigDecimal.ZERO;
        BigDecimal earned = BigDecimal.ZERO, inProgress = BigDecimal.ZERO;
        for (Item i : items) {
            if (i.excluded()) continue;
            if (i.grade() == null) {
                inProgress = inProgress.add(i.credit());
                continue;
            }
            if (!GradeTable.FAIL.equals(i.grade()) && !GradeTable.NON_PASS.equals(i.grade())) earned = earned.add(i.credit());
            BigDecimal p = GradeTable.pointsOf(i.grade(), scale);
            if (p == null) continue;                                 // P/NP
            points = points.add(p.multiply(i.credit()));
            gpaCredits = gpaCredits.add(i.credit());
            if (i.major()) {
                majorPoints = majorPoints.add(p.multiply(i.credit()));
                majorCredits = majorCredits.add(i.credit());
            }
        }
        return new Summary(average(points, gpaCredits), average(majorPoints, majorCredits), earned, gpaCredits, inProgress);
    }

    // 졸업 목표 대비 진행률(%): 내림, 100을 넘지 않음. 목표가 없으면 null
    public static Integer progressPercent(BigDecimal earned, Integer graduationCredit) {
        if (graduationCredit == null || graduationCredit <= 0) return null;
        int percent = earned.multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(graduationCredit), 0, RoundingMode.DOWN).intValue();
        return Math.min(percent, 100);
    }

    private static BigDecimal average(BigDecimal points, BigDecimal credits) {
        return credits.signum() == 0 ? null : points.divide(credits, 2, RoundingMode.HALF_UP);
    }
}
