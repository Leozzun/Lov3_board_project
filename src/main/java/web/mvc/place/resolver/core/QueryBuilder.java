package web.mvc.place.resolver.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 장소 하나를 찾기 위한 검색어 변형을 만들어요 (기본 최대 3개, LOV3는 Google 비용 때문에 2개: place-resolver.max-queries). */
public final class QueryBuilder {

    private static final int MAX_QUERIES = 3;

    private QueryBuilder() {
    }

    public static List<String> build(Mention m) {
        return build(m, MAX_QUERIES);
    }

    public static List<String> build(Mention m, int maxQueries) {
        Set<String> qs = new LinkedHashSet<>();
        String name = m.name().trim();
        if (name.isEmpty()) {
            return List.of();
        }
        String region = mostSpecificRegion(m.region());
        String base = KoreanText.baseName(name);

        if (!region.isEmpty()) {
            qs.add(region + " " + name);
        }
        qs.add(name);
        if (!region.isEmpty() && !base.equals(name)) {
            qs.add(region + " " + base);
        }
        String compact = name.replaceAll("\\s+", "");
        if (!compact.equals(name)) {
            qs.add(compact);
        }

        List<String> list = new ArrayList<>(qs);
        return list.size() > maxQueries ? list.subList(0, maxQueries) : list;
    }

    /** "서울 성수동"이면 가장 구체적인 마지막 토큰("성수동"). */
    private static String mostSpecificRegion(String hint) {
        List<String> tokens = RegionAliases.tokens(hint);
        return tokens.isEmpty() ? "" : tokens.get(tokens.size() - 1);
    }
}
