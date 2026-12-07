package web.mvc.place.resolver.core;

/** AI가 글에서 뽑아낸 장소 언급 하나. */
public record Mention(String name, String region, String category, String evidence) {
    public Mention {
        name = name == null ? "" : name.trim();
        region = region == null ? "" : region.trim();
        category = category == null ? "" : category.trim();
        evidence = evidence == null ? "" : evidence.trim();
    }
}
