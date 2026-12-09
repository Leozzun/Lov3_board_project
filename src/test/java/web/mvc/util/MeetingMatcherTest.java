package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.util.MeetingMatcher.Candidate;
import web.mvc.util.MeetingMatcher.Pair;
import web.mvc.util.MeetingMatcher.Result;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// U5-2 매칭 규칙 (SPEC 9-4)
class MeetingMatcherTest {

    private long seq = 0;

    private Candidate c(String gender, String group) {
        seq++;
        return new Candidate(seq, 100 + seq, gender, group, seq);
    }

    private static List<Long> members(List<Candidate> team) {
        return team.stream().map(Candidate::memberNo).toList();
    }

    @Test
    void 같은_과_팀과_다른_과_팀이_모이면_매칭_대표는_가장_먼저_신청한_사람() {
        List<Candidate> w = new ArrayList<>();
        Candidate first = c("MALE", "컴소");
        w.add(first);
        w.add(c("FEMALE", "경영"));
        w.add(c("MALE", "컴소"));
        w.add(c("FEMALE", "경영"));
        Result r = MeetingMatcher.match(w, 2, Set.of()).orElseThrow();
        assertThat(r.teamA()).allMatch(x -> x.group().equals("컴소") && x.gender().equals("MALE"));
        assertThat(r.teamB()).allMatch(x -> x.group().equals("경영") && x.gender().equals("FEMALE"));
        assertThat(r.leader()).isEqualTo(first);
    }

    @Test
    void 인원이_모자라면_매칭_안_됨_섞인_팀도_안_만듦() {
        List<Candidate> w = new ArrayList<>(List.of(c("MALE", "컴소"), c("MALE", "컴소"), c("FEMALE", "경영"), c("FEMALE", "디자인")));
        assertThat(MeetingMatcher.match(w, 2, Set.of())).isEmpty();          // 여자 쪽이 과가 달라 팀이 안 됨
        w.add(c("MALE", "경영"));
        assertThat(MeetingMatcher.match(w, 3, Set.of())).isEmpty();          // 3:3인데 2명뿐
    }

    @Test
    void 상대_성별은_같은_과_사람이면_안_됨() {
        List<Candidate> w = List.of(c("MALE", "컴소"), c("MALE", "컴소"), c("FEMALE", "컴소"), c("FEMALE", "컴소"));
        assertThat(MeetingMatcher.match(w, 2, Set.of())).isEmpty();
    }

    @Test
    void 학팅은_그룹이_학교_같은_학교끼리는_안_만남() {
        List<Candidate> w = List.of(c("MALE", "1"), c("MALE", "1"), c("FEMALE", "1"), c("FEMALE", "1"), c("FEMALE", "2"), c("FEMALE", "2"));
        Result r = MeetingMatcher.match(w, 2, Set.of()).orElseThrow();
        assertThat(r.teamB()).allMatch(x -> x.group().equals("2"));
    }

    @Test
    void 여러_조합이_되면_가장_먼저_신청한_사람이_들어간_쪽부터() {
        Candidate f1 = c("FEMALE", "경영");          // 1번
        Candidate m1 = c("MALE", "컴소");
        Candidate m2 = c("MALE", "컴소");
        Candidate f2 = c("FEMALE", "경영");
        Candidate m3 = c("MALE", "기계");
        Candidate m4 = c("MALE", "기계");
        Result r = MeetingMatcher.match(List.of(f1, m1, m2, f2, m3, m4), 2, Set.of()).orElseThrow();
        assertThat(members(r.teamA())).containsExactly(f1.memberNo(), f2.memberNo());
        assertThat(members(r.teamB())).containsExactly(m1.memberNo(), m2.memberNo());   // 컴소가 기계보다 먼저 다 모임
        assertThat(r.leader()).isEqualTo(f1);
    }

    @Test
    void 그룹_안에서는_먼저_신청한_사람부터_팀_인원만큼() {
        Candidate m1 = c("MALE", "컴소"), m2 = c("MALE", "컴소"), m3 = c("MALE", "컴소");
        Candidate f1 = c("FEMALE", "경영"), f2 = c("FEMALE", "경영");
        Result r = MeetingMatcher.match(List.of(m3, f2, m1, f1, m2), 2, Set.of()).orElseThrow();   // 입력 순서와 상관없이 order 기준
        assertThat(members(r.teamA())).containsExactly(m1.memberNo(), m2.memberNo());
    }

    @Test
    void 차단이나_이전_매칭_상대는_같은_매칭에_넣지_않고_다음_사람으로() {
        Candidate m1 = c("MALE", "컴소"), m2 = c("MALE", "컴소");
        Candidate f1 = c("FEMALE", "경영"), f2 = c("FEMALE", "경영"), f3 = c("FEMALE", "경영");
        Set<Pair> excluded = Set.of(Pair.of(m2.memberNo(), f1.memberNo()));
        Result r = MeetingMatcher.match(List.of(m1, m2, f1, f2, f3), 2, excluded).orElseThrow();
        assertThat(members(r.teamB())).containsExactly(f2.memberNo(), f3.memberNo());
        // 같은 팀 안의 제외 쌍도
        Set<Pair> sameTeam = Set.of(Pair.of(m1.memberNo(), m2.memberNo()));
        assertThat(MeetingMatcher.match(List.of(m1, m2, f1, f2), 2, sameTeam)).isEmpty();
    }

    @Test
    void 사인사_매칭_한_번에_하나_남은_사람으로_다시() {
        List<Candidate> w = new ArrayList<>();
        for (int i = 0; i < 8; i++) w.add(c("MALE", "컴소"));
        for (int i = 0; i < 4; i++) w.add(c("FEMALE", "경영"));
        for (int i = 0; i < 4; i++) w.add(c("FEMALE", "간호"));
        Optional<Result> first = MeetingMatcher.match(w, 4, Set.of());
        assertThat(first).isPresent();
        w.removeAll(first.get().teamA());
        w.removeAll(first.get().teamB());
        Result second = MeetingMatcher.match(w, 4, Set.of()).orElseThrow();
        assertThat(second.teamA().get(0).group()).isEqualTo("컴소");
        assertThat(second.teamB().get(0).group()).isNotEqualTo(first.get().teamB().get(0).group());
        w.removeAll(second.teamA());
        w.removeAll(second.teamB());
        assertThat(MeetingMatcher.match(w, 4, Set.of())).isEmpty();
    }
}
