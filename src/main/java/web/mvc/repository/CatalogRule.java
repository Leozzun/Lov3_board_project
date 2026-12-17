package web.mvc.repository;

import web.mvc.util.CatalogCourse;

/**
 * 과목 목록에 "누구를 세고 언제 보이는지" (SPEC 7-6). 묶음·과목 목록·자동완성 쿼리가 모두 이 조각을 씀 → 규칙을 바꾸면 여기만
 * 별칭: s = TimetableSemester, m = Member(LEFT JOIN, s.memberNo)
 * - 세는 것: 관리자 등록분 + 활동 중인 다른 회원. 보는 사람(:viewer) 것은 처음부터 빼서, 내가 과목을 넣거나 지워도 결과가 달라지지 않음
 *   (안내를 안 본 회원·쓰지 않기는 학기에 표시가 없어서, 탈퇴는 행이 없어서 빠짐)
 * - 보이는 것: 서로 다른 회원 2명(CatalogCourse.MIN_MEMBERS) 이상이거나 관리자 등록분이 있음
 */
final class CatalogRule {

    private CatalogRule() {
    }

    static final String SCOPE = "s.shareSchoolId = :schoolId AND s.year = :year AND s.term = :term ";

    static final String COUNTED = "AND (s.memberNo IS NULL OR (m.status = 'ACTIVE' AND s.memberNo <> :viewer)) ";

    static final String VISIBLE = "HAVING COUNT(DISTINCT s.memberNo) >= " + CatalogCourse.MIN_MEMBERS + " OR COUNT(s.memberNo) < COUNT(s.timetableSemesterId) ";
}
