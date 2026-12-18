package web.mvc.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// U4-7 합치기 화면 후보: 비슷한 학과 이름
class DepartmentSimilarityTest {

    private static double s(String a, String b) {
        return DepartmentSimilarity.score(DepartmentKey.of(a), DepartmentKey.of(b));
    }

    @Test
    void 품거나_줄임말이거나_글자가_많이_겹치면_후보() {
        assertThat(s("간호과", "간호학과")).isGreaterThanOrEqualTo(DepartmentSimilarity.CANDIDATE_MIN);
        assertThat(s("컴공", "컴퓨터공학과")).isGreaterThanOrEqualTo(DepartmentSimilarity.CANDIDATE_MIN);
        assertThat(s("정보통신공학과", "정보통신공학전공")).isEqualTo(1.0);
        assertThat(s("소프트웨어학과", "소프트웨어융합학과")).isGreaterThanOrEqualTo(DepartmentSimilarity.CANDIDATE_MIN);
        assertThat(s("간호과", "간호학과")).isGreaterThan(s("간호과", "간호보건학부"));       // 더 가까운 쪽이 앞
    }

    @Test
    void 관계없으면_후보_아님() {
        assertThat(s("천문우주과", "컴퓨터공학과")).isLessThan(DepartmentSimilarity.CANDIDATE_MIN);
        assertThat(s("경영학과", "경찰행정학과")).isLessThan(DepartmentSimilarity.CANDIDATE_MIN);
        assertThat(DepartmentSimilarity.score(null, "간호")).isZero();
        assertThat(DepartmentSimilarity.score("간", "간호")).isLessThan(DepartmentSimilarity.CANDIDATE_MIN);
    }
}
