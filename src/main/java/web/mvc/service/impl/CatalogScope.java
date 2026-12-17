package web.mvc.service.impl;

import web.mvc.domain.Member;
import web.mvc.domain.TimetableSemester;
import web.mvc.exception.TimetableException;
import web.mvc.util.DepartmentKey;
import web.mvc.util.SemesterCalendar;

import java.time.LocalDate;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * 과목 목록을 보는 사람의 범위 (묶음·과목 목록·자동완성 공용): 학교·학기·학과 비교값(학과가 없으면 null)
 * 학교·학과는 요청이 아니라 회원 정보에서 읽음. 활동 중 + 학교 인증 + 이번 학기 이후가 아니면 이유를 구분하지 않고 같은 404
 */
record CatalogScope(Member member, Long schoolId, int year, String term, String departmentKey) {

    // member가 null이면(없는 회원) 같은 404
    static CatalogScope of(Member member, int year, String term, LocalDate today, Supplier<TimetableException> notFound) {
        String t = term == null ? "" : term.strip().toUpperCase(Locale.ROOT);
        if (member == null || !Member.STATUS_ACTIVE.equals(member.getStatus()) || !member.isSchoolVerified() || !TimetableSemester.TERMS.contains(t)
                || SemesterCalendar.isBefore(year, t, SemesterCalendar.currentOf(today))) throw notFound.get();
        return new CatalogScope(member, member.getSchool().getSchoolId(), year, t, DepartmentKey.of(member.getDepartment()));
    }
}
