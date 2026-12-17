package web.mvc.util;

import web.mvc.domain.TimetableCourse;
import web.mvc.dto.timetable.CourseTimeDto;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;

/**
 * 여러 회원이 넣은 같은 과목을 하나로 (SPEC 7-6). 순수 함수
 * - 교수·강의실·학점은 서로 다른 회원 2명 이상이 같게 넣은 값만. 그런 값이 둘 이상이면 많은 쪽, 똑같이 많으면 비움
 * - 관리자 등록분이 있으면 그 값을 그대로
 * - 이름은 가장 많이 쓴 표기 (띄어쓰기 차이), 전공 여부·성적·색은 안 봄
 */
public record CatalogCourse(String name, String professor, String room, BigDecimal credit, List<CourseTimeDto> times) {

    public static final int MIN_MEMBERS = 2;      // 목록에 보이는 기준(CatalogRule)과 값 채우는 기준

    // 한 사람(또는 관리자 등록분 하나)의 시간표
    public record Owner(boolean admin, List<TimetableCourse> courses) {
    }

    // 같은 묶음인 시간표들 → 과목 목록 (이름순). withTimes가 false면 시간은 비움 (목록 화면용)
    public static List<CatalogCourse> ofBundle(List<Owner> owners, boolean withTimes) {
        Optional<Owner> admin = owners.stream().filter(Owner::admin).findFirst();
        List<Owner> used = admin.map(List::of).orElse(owners);
        Map<String, List<List<TimetableCourse>>> byName = new TreeMap<>();
        for (Owner o : used) {
            Map<String, List<TimetableCourse>> mine = new LinkedHashMap<>();
            for (TimetableCourse c : o.courses()) mine.computeIfAbsent(TimetableShareHash.normalize(c.getName()), k -> new ArrayList<>()).add(c);
            mine.forEach((name, rows) -> byName.computeIfAbsent(name, k -> new ArrayList<>()).add(rows));
        }
        return byName.values().stream().map(rows -> of(rows, admin.isPresent(), withTimes)).toList();
    }

    // perOwner: 사람마다 이 과목의 행 (한 사람이 시간을 나눠 같은 이름으로 여러 번 넣었을 수 있음)
    private static CatalogCourse of(List<List<TimetableCourse>> perOwner, boolean admin, boolean withTimes) {
        int min = admin ? 1 : MIN_MEMBERS;
        return new CatalogCourse(
                name(perOwner),
                agreed(perOwner, rows -> one(rows, TimetableCourse::getProfessor), TimetableShareHash::normalize, min),
                agreed(perOwner, rows -> one(rows, TimetableCourse::getRoom), TimetableShareHash::normalize, min),
                agreed(perOwner, rows -> rows.stream().map(TimetableCourse::getCredit).reduce(BigDecimal.ZERO, BigDecimal::add), c -> c.stripTrailingZeros().toPlainString(), min),
                withTimes ? times(perOwner.get(0)) : List.of());
    }

    // 한 사람의 값: 적은 값이 하나뿐일 때만 (나눠 넣은 행끼리 다르면 없음)
    private static String one(List<TimetableCourse> rows, Function<TimetableCourse, String> get) {
        Map<String, String> values = new LinkedHashMap<>();
        for (TimetableCourse c : rows) {
            String v = get.apply(c);
            if (v != null && !v.isBlank()) values.putIfAbsent(TimetableShareHash.normalize(v), v);
        }
        return values.size() == 1 ? values.values().iterator().next() : null;
    }

    private static <T> T agreed(List<List<TimetableCourse>> perOwner, Function<List<TimetableCourse>, T> value, Function<T, String> key, int min) {
        Map<String, List<T>> votes = new HashMap<>();
        for (List<TimetableCourse> rows : perOwner) {
            T v = value.apply(rows);
            if (v != null) votes.computeIfAbsent(key.apply(v), k -> new ArrayList<>()).add(v);
        }
        int max = votes.values().stream().mapToInt(List::size).max().orElse(0);
        if (max < min) return null;
        List<List<T>> top = votes.values().stream().filter(l -> l.size() == max).toList();
        return top.size() == 1 ? mostCommon(top.get(0)) : null;
    }

    private static String name(List<List<TimetableCourse>> perOwner) {
        return mostCommon(perOwner.stream().map(rows -> rows.get(0).getName()).toList());
    }

    // 가장 많은 표기, 같으면 글자순
    private static <T> T mostCommon(List<T> values) {
        Map<T, Integer> counts = new HashMap<>();
        values.forEach(v -> counts.merge(v, 1, Integer::sum));
        return counts.entrySet().stream().min(Comparator.comparing((Map.Entry<T, Integer> e) -> -e.getValue()).thenComparing(e -> e.getKey().toString()))
                .map(Map.Entry::getKey).orElseThrow();
    }

    // 한 사람이 넣은 같은 과목 행들의 시간 (비교값과 같은 방식으로 합침)
    public static List<CourseTimeDto> times(List<TimetableCourse> rows) {
        List<CourseTimeDto> all = rows.stream().flatMap(c -> c.getTimes().stream())
                .map(t -> new CourseTimeDto(t.getDayOfWeek(), t.getStartTime(), t.getEndTime())).toList();
        return TimetableDraftParser.mergeTimes(all, TimetableDraftParser.DEFAULT_MERGE_GAP_MINUTES);
    }

    // 학점 합계. 모르는 과목이 있으면 null
    public static BigDecimal credits(List<CatalogCourse> courses) {
        if (courses.stream().anyMatch(c -> c.credit() == null)) return null;
        return courses.stream().map(CatalogCourse::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
