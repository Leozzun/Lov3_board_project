package web.mvc.place.resolver.resolve;

import web.mvc.place.resolver.core.Confidence;
import web.mvc.place.resolver.core.Mention;
import web.mvc.place.resolver.core.ScoredCandidate;
import java.util.List;

/** 글에서 뽑은 장소 하나 + 신뢰도 + 점수 순 후보 목록. */
public record ResolvedMention(Mention mention, Confidence confidence, List<ScoredCandidate> candidates) {
}
