package web.mvc.place.resolver.resolve;

import java.util.List;

public record ResolveResult(List<ResolvedMention> items, String overallRegion, Timings timings) {
}
