package web.mvc.service;

import web.mvc.domain.Member;
import web.mvc.domain.SchoolDepartment;
import web.mvc.dto.school.SchoolDepartmentListResDto;

// 회원: 내 학교 학과 목록 (U4-7, SPEC 2-6)
public interface SchoolDepartmentService {

    // 내 학교의 숨기지 않은 학과 (학교가 없으면 404)
    SchoolDepartmentListResDto getMyDepartments(Long memberNo);

    // 학과 저장 때 고른 학과 확인: 내 학교의 학과이고 숨기지 않았거나(지금 고른 학과면 숨겨도 그대로 둠) → 그 학과, 아니면 400
    SchoolDepartment pickable(Member member, Long departmentId);
}
