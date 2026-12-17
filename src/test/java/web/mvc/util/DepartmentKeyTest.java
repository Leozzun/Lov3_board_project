package web.mvc.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// 시간표 공유: 학과 비교값 (SPEC 7-6)
class DepartmentKeyTest {

    @Test
    void 적는_방식이_달라도_같은_학과() {
        String key = DepartmentKey.of("컴퓨터공학과");
        assertThat(key).isEqualTo("컴퓨터공학");
        assertThat(DepartmentKey.of("컴퓨터공학부")).isEqualTo(key);
        assertThat(DepartmentKey.of(" 컴퓨터 공학 전공 ")).isEqualTo(key);
        assertThat(DepartmentKey.of("컴퓨터​공학 과")).isEqualTo(key);                       // 보이지 않는 글자
        assertThat(DepartmentKey.of(java.text.Normalizer.normalize("컴퓨터공학과", java.text.Normalizer.Form.NFD))).isEqualTo(key);
        assertThat(DepartmentKey.of("ＩＴ융합과")).isEqualTo(DepartmentKey.of("it 융합부"));
    }

    @Test
    void 다른_학과는_다르고_끝_글자는_하나만_뗌() {
        assertThat(DepartmentKey.of("컴퓨터공학과")).isNotEqualTo(DepartmentKey.of("컴퓨터정보과"));
        assertThat(DepartmentKey.of("자유전공학부")).isEqualTo("자유전공학");
        assertThat(DepartmentKey.of("치위생과(야간)")).isEqualTo("치위생과(야간)");
    }

    @Test
    void 비어_있으면_null_뗄_것밖에_없으면_그대로_길면_60자() {
        assertThat(DepartmentKey.of(null)).isNull();
        assertThat(DepartmentKey.of(" 　 ")).isNull();
        assertThat(DepartmentKey.of("과")).isEqualTo("과");
        assertThat(DepartmentKey.of("전공")).isEqualTo("전공");
        assertThat(DepartmentKey.of("㈜".repeat(30))).hasSize(60);                                  // 풀어 쓰면 90자
    }
}
