package web.mvc.util;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IP별 1분 고정 창 호출 제한 (서버 메모리, 단일 EC2라 충분). DB에 남기지 않음
 * 오래된 창은 맵이 커질 때 한 번에 정리
 */
public class IpRateLimiter {

    private static final int CLEANUP_SIZE = 10_000;

    private final int perMinute;
    private final Clock clock;
    private final ConcurrentHashMap<String, long[]> windows = new ConcurrentHashMap<>();   // ip → {분, 횟수}

    public IpRateLimiter(int perMinute, Clock clock) {
        this.perMinute = perMinute;
        this.clock = clock;
    }

    // 허용이면 true
    public boolean tryAcquire(String ip) {
        long minute = clock.millis() / 60_000;
        if (windows.size() > CLEANUP_SIZE) {
            windows.entrySet().removeIf(e -> e.getValue()[0] != minute);
        }
        long[] w = windows.compute(ip == null ? "" : ip, (k, v) -> {
            if (v == null || v[0] != minute) return new long[]{minute, 1};
            v[1]++;
            return v;
        });
        return w[1] <= perMinute;
    }
}
