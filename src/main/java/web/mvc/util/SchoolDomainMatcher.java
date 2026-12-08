package web.mvc.util;

import web.mvc.domain.SchoolDomain;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 메일 주소 → 학교 도메인 (순수 함수, UNIV3 U2)
 * 1) @ 뒷부분이 등록된 도메인과 정확히 일치하면 그 도메인
 * 2) 아니면 상위 도메인으로 한 단계씩 올라가며 "하위 도메인 포함"(includeSubdomains)인 도메인과만 맞춤
 *    예: a.g.shingu.ac.kr → g.shingu.ac.kr (옵션이 켜져 있을 때만). 기본은 하위 도메인 인정 안 함
 */
public final class SchoolDomainMatcher {

    private SchoolDomainMatcher() {
    }

    // 메일의 @ 뒷부분 (소문자). 형식이 이상하면 빈 문자열
    public static String domainOf(String email) {
        if (email == null) return "";
        String e = email.strip().toLowerCase(Locale.ROOT);
        int at = e.lastIndexOf('@');
        return at < 0 ? "" : e.substring(at + 1);
    }

    public static Optional<SchoolDomain> match(String domain, List<SchoolDomain> domains) {
        if (domain == null || domain.isBlank()) return Optional.empty();
        Map<String, SchoolDomain> byDomain = domains.stream()
                .collect(Collectors.toMap(d -> d.getDomain().toLowerCase(Locale.ROOT), Function.identity(), (a, b) -> a));
        String d = domain.toLowerCase(Locale.ROOT);
        SchoolDomain exact = byDomain.get(d);
        if (exact != null) return Optional.of(exact);
        int dot = d.indexOf('.');
        while (dot >= 0 && dot < d.length() - 1) {
            d = d.substring(dot + 1);
            SchoolDomain parent = byDomain.get(d);
            if (parent != null && parent.isIncludeSubdomains()) return Optional.of(parent);
            dot = d.indexOf('.');
        }
        return Optional.empty();
    }
}
