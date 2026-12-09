package web.mvc.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 미팅 매칭 규칙 (U5-2, SPEC 9-4). DB 없이 단위 테스트할 수 있는 순수 함수
 * - 같은 성별·같은 그룹(과팅 = 학과, 학팅 = 학교) 사람이 팀 인원만큼 모이면 한 팀
 * - 상대 성별에서 다른 그룹 사람이 팀 인원만큼 모이면 상대 팀 → 매칭 (섞인 팀은 만들지 않음: 과 대 과, 학교 대 학교)
 * - 제외 쌍(차단 관계, 이전에 같은 매칭에 있던 사람)은 같은 매칭에 넣지 않음
 * - "먼저" = 신청 순서(order). 그룹 안에서는 먼저 신청한 사람부터, 되는 조합이 여럿이면
 *   ① 가장 먼저 신청한 사람이 들어간 조합 ② 그다음 마지막 사람이 더 일찍 신청한 조합 ③ 그룹 이름 순
 * - 팀은 그룹 안에서 앞사람부터 서로 제외 쌍이 없는 사람을 고름(탐욕). 모든 조합을 다 보지는 않음 (인원이 작아 충분)
 * 한 번 부르면 매칭 하나만 돌려줌 → 서비스가 남은 사람으로 다시 불러서 더 이상 없을 때까지
 */
public final class MeetingMatcher {

    public static final String MALE = "MALE";
    public static final String FEMALE = "FEMALE";

    private MeetingMatcher() {
    }

    // order: 신청 순서 (처음 신청 시각 기준, 같으면 신청 번호). group: 과팅 학과 / 학팅 school_id
    public record Candidate(long applicationId, long memberNo, String gender, String group, long order) {
    }

    // teamA = 가장 먼저 신청한 사람(대표)이 있는 팀
    public record Result(List<Candidate> teamA, List<Candidate> teamB) {
        public Candidate leader() {
            return teamA.stream().min(Comparator.comparingLong(Candidate::order)).orElseThrow();
        }
    }

    // 제외 쌍은 작은 번호가 앞
    public record Pair(long a, long b) {
        public static Pair of(long x, long y) {
            return x < y ? new Pair(x, y) : new Pair(y, x);
        }
    }

    public static Optional<Result> match(List<Candidate> waiting, int teamSize, Set<Pair> excluded) {
        Map<String, List<Candidate>> groups = new LinkedHashMap<>();
        waiting.stream().sorted(Comparator.comparingLong(Candidate::order))
                .forEach(c -> groups.computeIfAbsent(c.gender() + "\u0000" + c.group(), k -> new ArrayList<>()).add(c));

        Result best = null;
        for (List<Candidate> mine : groups.values()) {
            Candidate first = mine.get(0);
            String opposite = MALE.equals(first.gender()) ? FEMALE : FEMALE.equals(first.gender()) ? MALE : null;
            if (opposite == null) continue;
            List<Candidate> teamA = pick(mine, teamSize, List.of(), excluded);
            if (teamA == null) continue;
            for (List<Candidate> theirs : groups.values()) {
                Candidate t = theirs.get(0);
                if (!opposite.equals(t.gender()) || t.group().equals(first.group())) continue;
                List<Candidate> teamB = pick(theirs, teamSize, teamA, excluded);
                if (teamB == null) continue;
                Result r = orient(teamA, teamB);
                if (best == null || better(r, best)) best = r;
            }
        }
        return Optional.ofNullable(best);
    }

    // 그룹 안에서 앞사람부터: 이미 고른 사람·상대 팀과 제외 쌍이 없는 사람을 teamSize명
    private static List<Candidate> pick(List<Candidate> group, int teamSize, List<Candidate> against, Set<Pair> excluded) {
        if (group.size() < teamSize) return null;
        List<Candidate> team = new ArrayList<>();
        for (Candidate c : group) {
            if (compatible(c, team, excluded) && compatible(c, against, excluded)) {
                team.add(c);
                if (team.size() == teamSize) return team;
            }
        }
        return null;
    }

    private static boolean compatible(Candidate c, List<Candidate> others, Set<Pair> excluded) {
        for (Candidate o : others) {
            if (excluded.contains(Pair.of(c.memberNo(), o.memberNo()))) return false;
        }
        return true;
    }

    private static Result orient(List<Candidate> x, List<Candidate> y) {
        return minOrder(x) <= minOrder(y) ? new Result(x, y) : new Result(y, x);
    }

    private static boolean better(Result r, Result best) {
        long rMin = Math.min(minOrder(r.teamA()), minOrder(r.teamB()));
        long bMin = Math.min(minOrder(best.teamA()), minOrder(best.teamB()));
        if (rMin != bMin) return rMin < bMin;
        long rMax = Math.max(maxOrder(r.teamA()), maxOrder(r.teamB()));
        long bMax = Math.max(maxOrder(best.teamA()), maxOrder(best.teamB()));
        if (rMax != bMax) return rMax < bMax;
        String rKey = r.teamA().get(0).group() + "\u0000" + r.teamB().get(0).group();
        String bKey = best.teamA().get(0).group() + "\u0000" + best.teamB().get(0).group();
        return rKey.compareTo(bKey) < 0;
    }

    private static long minOrder(List<Candidate> team) {
        return team.stream().mapToLong(Candidate::order).min().orElse(Long.MAX_VALUE);
    }

    private static long maxOrder(List<Candidate> team) {
        return team.stream().mapToLong(Candidate::order).max().orElse(Long.MAX_VALUE);
    }
}
