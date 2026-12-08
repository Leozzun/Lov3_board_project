package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.domain.School;
import web.mvc.domain.SchoolDomain;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// U2: 메일 도메인 → 학교 (정확히 일치, 하위 도메인은 옵션이 켜진 도메인만)
class SchoolDomainMatcherTest {

    private static SchoolDomain domain(String name, String domain, boolean sub) {
        School s = new School();
        s.setSchoolName(name);
        SchoolDomain d = new SchoolDomain();
        d.setSchool(s);
        d.setDomain(domain);
        d.setIncludeSubdomains(sub);
        return d;
    }

    private final List<SchoolDomain> domains = List.of(
            domain("신구대학교", "g.shingu.ac.kr", false),
            domain("서울대학교", "snu.ac.kr", false),
            domain("하위포함대학교", "uni.ac.kr", true));

    private String school(String email) {
        return SchoolDomainMatcher.match(SchoolDomainMatcher.domainOf(email), domains).map(d -> d.getSchool().getSchoolName()).orElse(null);
    }

    @Test
    void 정확히_일치하는_도메인만() {
        assertThat(school("20261234@g.shingu.ac.kr")).isEqualTo("신구대학교");
        assertThat(school("  Student@SNU.AC.KR ")).isEqualTo("서울대학교");     // 대소문자·공백
        assertThat(school("a@shingu.ac.kr")).isNull();                         // 상위 도메인은 안 됨
        assertThat(school("a@x.g.shingu.ac.kr")).isNull();                     // 하위 도메인은 옵션 없으면 안 됨
        assertThat(school("a@gmail.com")).isNull();
    }

    @Test
    void 하위_도메인_포함_옵션이면_하위_도메인도() {
        assertThat(school("a@uni.ac.kr")).isEqualTo("하위포함대학교");
        assertThat(school("a@mail.uni.ac.kr")).isEqualTo("하위포함대학교");
        assertThat(school("a@x.y.uni.ac.kr")).isEqualTo("하위포함대학교");
        assertThat(school("a@notuni.ac.kr")).isNull();                         // 이름이 겹쳐도 점 경계가 아니면 아님
    }

    @Test
    void 형식이_이상하면_없음() {
        assertThat(SchoolDomainMatcher.domainOf("no-at-sign")).isEmpty();
        assertThat(school("")).isNull();
        assertThat(school(null)).isNull();
    }
}
