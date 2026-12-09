package web.mvc.util;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IP별 고정 창 호출 제한 (기본 1분, 서버 메모리, 단일 EC2라 충분). DB에 남기지 않음 → 서버를 다시 켜면 횟수가 초기화됨
 * 오래된 창은 맵이 커질 때 한 번에 정리
 */
public class IpRateLimiter {

    private static final int CLEANUP_SIZE = 10_000;

    private final int limit;
    private final long windowMillis;
    private final Clock clock;
    private final ConcurrentHashMap<String, long[]> windows = new ConcurrentHashMap<>();   // ip → {창 번호, 횟수}

    public IpRateLimiter(int perMinute, Clock clock) {
        this(perMinute, 60_000L, clock);
    }

    public IpRateLimiter(int limit, long windowMillis, Clock clock) {
        this.limit = limit;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    // 허용이면 true
    public boolean tryAcquire(String ip) {
        long window = clock.millis() / windowMillis;
        if (windows.size() > CLEANUP_SIZE) {
            windows.entrySet().removeIf(e -> e.getValue()[0] != window);
        }
        long[] w = windows.compute(ip == null ? "" : ip, (k, v) -> {
            if (v == null || v[0] != window) return new long[]{window, 1};
            v[1]++;
            return v;
        });
        return w[1] <= limit;
    }
}
