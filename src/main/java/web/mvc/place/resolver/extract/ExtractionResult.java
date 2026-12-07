package web.mvc.place.resolver.extract;

import web.mvc.place.resolver.core.Mention;
import java.util.List;

public record ExtractionResult(List<Mention> mentions, String overallRegion) {
}
