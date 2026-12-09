package web.mvc.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

// 시간표 AI 출력 원문 로그(timetable.ai.log-raw-output)는 로컬 전용: prod 프로필이면 설정이 true여도 꺼짐
class TimetableRawOutputLogTest {

    private static MockEnvironment env(String... profiles) {
        MockEnvironment e = new MockEnvironment();
        e.setActiveProfiles(profiles);
        return e;
    }

    @Test
    void dev에서_true면_켜짐() {
        assertThat(TimetableParseServiceImpl.rawOutputLogEnabled(true, env("dev"))).isTrue();
        assertThat(TimetableParseServiceImpl.rawOutputLogEnabled(false, env("dev"))).isFalse();
    }

    @Test
    void prod에서는_true여도_꺼짐() {
        assertThat(TimetableParseServiceImpl.rawOutputLogEnabled(true, env("prod"))).isFalse();
        assertThat(TimetableParseServiceImpl.rawOutputLogEnabled(true, env("dev", "prod"))).isFalse();
    }
}
