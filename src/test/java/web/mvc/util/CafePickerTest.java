package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.util.CafePicker.Candidate;
import web.mvc.util.CafePicker.Criteria;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 추천 카페 고르기 (U5-3 보완): 사진·평점·리뷰 수 조건, 점수 순, 모자라면 리뷰 → 평점 순서로 낮춰 채우기
class CafePickerTest {

    private static final Criteria K = new Criteria(3, 4.0, 30, 3.5, 10);

    private static Candidate c(String id, Double rating, Integer reviews, boolean photo) {
        return new Candidate(id, rating, reviews, photo);
    }

    @Test
    void 사진_없는_곳_평점_낮은_곳_리뷰_적은_곳은_빠지고_점수순_3곳() {
        List<Candidate> pool = List.of(
                c("noPhoto", 4.9, 900, false),      // 사진 없음 → 어느 단계에서도 제외
                c("lowRating", 3.2, 500, true),     // 평점 낮음
                c("fewReviews", 4.8, 5, true),      // 리뷰 적음
                c("a", 4.2, 50, true),
                c("b", 4.5, 300, true),
                c("c", 4.0, 30, true),              // 경계값 포함
                c("d", 4.1, 1000, true));
        // 점수: d 4.1·ln1001≈28.3, b 4.5·ln301≈25.7, a 4.2·ln51≈16.5, c 4.0·ln31≈13.7
        assertThat(CafePicker.pick(pool, K)).containsExactly("d", "b", "a");
    }

    @Test
    void 모자라면_리뷰_기준부터_낮춰_채운다() {
        List<Candidate> pool = List.of(
                c("good", 4.3, 200, true),
                c("fewReviews", 4.6, 15, true),      // 2단계(리뷰 10 이상)
                c("lowRating", 3.7, 400, true),      // 3단계(평점 3.5 이상)
                c("tiny", 4.9, 3, true));            // 4단계(아무 데나)
        assertThat(CafePicker.pick(pool, K)).containsExactly("good", "fewReviews", "lowRating");
    }

    @Test
    void 평점_기준까지_낮춰도_없으면_사진_있는_곳_인기순() {
        List<Candidate> pool = List.of(
                c("noPhoto", 4.9, 900, false),
                c("p1", null, null, true),
                c("p2", 2.0, 1, true),
                c("good", 4.4, 80, true));
        assertThat(CafePicker.pick(pool, K)).containsExactly("good", "p1", "p2");
    }

    @Test
    void 사진_있는_곳이_모자라면_있는_만큼만() {
        assertThat(CafePicker.pick(List.of(c("x", 4.5, 100, false), c("y", 4.5, 100, true)), K)).containsExactly("y");
        assertThat(CafePicker.pick(List.of(), K)).isEmpty();
    }
}
