package web.mvc.service.impl;

import web.mvc.domain.Member;
import web.mvc.domain.TimetableSemester;
import web.mvc.exception.TimetableException;
import web.mvc.util.SemesterCalendar;

import java.time.LocalDate;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 과목 목록을 보는 사람의 범위 (묶음·과목 목록·자동완성 공용): 학교·학기·학과 비교값(학과가 없으면 null)
 * 학교·학과는 요청이 아니라 회원 정보에서 읽음. 활동 중 + 학교 인증 + 이번 학기 이후가 아니면 이유를 구분하지 않고 같은 404
 */
record CatalogScope(Member member, Long schoolId, int year, String term, String departmentKey) {

    // 관리자 화면: 아무도 빼지 않고 셈 (회원 번호 0은 없음)
    static final Long NO_VIEWER = 0L;

    // member가 null이면(없는 회원) 같은 404
    // 학과 비교값은 DepartmentKeyService로 (U4-7: 목록 학과·합치기 반영)
    static CatalogScope of(Member member, int year, String term, LocalDate today, Function<Member, String> departmentKey, Supplier<TimetableException> notFound) {
        String t = term == null ? "" : term.strip().toUpperCase(Locale.ROOT);
        if (member == null || !Member.STATUS_ACTIVE.equals(member.getStatus()) || !member.isSchoolVerified() || !TimetableSemester.TERMS.contains(t)
                || SemesterCalendar.isBefore(year, t, SemesterCalendar.currentOf(today))) throw notFound.get();
        return new CatalogScope(member, member.getSchool().getSchoolId(), year, t, departmentKey.apply(member));
    }
}
