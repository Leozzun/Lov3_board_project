package web.mvc.place.resolver.resolve;

/** 단계별 걸린 시간(밀리초). */
public record Timings(long extractMs, long searchMs, long scoreMs, long totalMs) {
}
