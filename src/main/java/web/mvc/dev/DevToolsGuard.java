package web.mvc.dev;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * dev 전용 도구(테스트 계정 만들기, 신청 목록) 안전장치 (U5-2)
 * ① 도구 빈은 @Profile("dev")라서 다른 프로필에서는 아예 등록되지 않음 → 주소가 404
 * ② 그래도 혹시 불리면 여기서 한 번 더: prod 프로필이 켜져 있거나 dev가 아니면 예외
 */
@Component
public class DevToolsGuard {

    private final Environment environment;

    public DevToolsGuard(Environment environment) {
        this.environment = environment;
    }

    public boolean enabled() {
        return enabled(environment);
    }

    public static boolean enabled(Environment env) {
        return env.acceptsProfiles(Profiles.of("dev")) && !env.acceptsProfiles(Profiles.of("prod"));
    }

    public void require() {
        if (!enabled()) throw new IllegalStateException("dev 전용 도구는 dev 프로필에서만 쓸 수 있어요.");
    }
}
