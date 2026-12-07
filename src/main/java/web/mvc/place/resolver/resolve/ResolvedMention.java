package web.mvc.place.resolver.resolve;

import web.mvc.place.resolver.core.Confidence;
import web.mvc.place.resolver.core.Mention;
import web.mvc.place.resolver.core.ScoredCandidate;
import java.util.List;

/**
 * 글에서 뽑은 장소 하나 + 신뢰도 + 점수 순 후보 목록.
 * searchLimited: 하루 검색 한도 때문에 검색어 일부(또는 전부)를 보내지 못함 → 화면에서 직접 검색 유도
 */
public record ResolvedMention(Mention mention, Confidence confidence, List<ScoredCandidate> candidates, boolean searchLimited) {
}
