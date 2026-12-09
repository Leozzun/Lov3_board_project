package web.mvc.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// U4-4: AI로 보내기 전 메일·전화번호·긴 숫자(학번) 가리기, 시각·날짜·짧은 숫자는 그대로
class PersonalInfoMaskerTest {

    @Test
    void 전화번호는_하이픈_공백_붙여쓰기_모두_가린다() {
        assertThat(PersonalInfoMasker.mask("연락 010-1234-5678 주세요")).isEqualTo("연락 [전화] 주세요");
        assertThat(PersonalInfoMasker.mask("010 1234 5678")).isEqualTo("[전화]");
        assertThat(PersonalInfoMasker.mask("01012345678")).isEqualTo("[전화]");
        assertThat(PersonalInfoMasker.mask("011-234-5678")).isEqualTo("[전화]");
        assertThat(PersonalInfoMasker.mask("학과 사무실 02-123-4567")).isEqualTo("학과 사무실 [전화]");
        assertThat(PersonalInfoMasker.mask("031 123 4567")).isEqualTo("[전화]");
    }

    @Test
    void 메일과_학번() {
        assertThat(PersonalInfoMasker.mask("20261234 홍길동 hong.gd@g.shingu.ac.kr")).isEqualTo("[숫자] 홍길동 [메일]");
        assertThat(PersonalInfoMasker.mask("학번:202612345")).isEqualTo("학번:[숫자]");
    }

    @Test
    void 시각_범위_날짜_짧은_숫자는_그대로() {
        String text = "자료구조 3학점 월 09:00-10:15 공학관 101호 (2026-03-02 개강) 수 13:30~14:45 1-2교시";
        assertThat(PersonalInfoMasker.mask(text)).isEqualTo(text);
        assertThat(PersonalInfoMasker.mask("월09:00-10:15,수09:00-10:15")).isEqualTo("월09:00-10:15,수09:00-10:15");
        assertThat(PersonalInfoMasker.mask("CS1234-01 분반")).isEqualTo("CS1234-01 분반");
    }
}
