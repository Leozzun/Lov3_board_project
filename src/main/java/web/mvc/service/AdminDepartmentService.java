package web.mvc.service;

import web.mvc.dto.school.SchoolDepartmentAdminResDto;
import web.mvc.dto.school.SchoolDepartmentReqDto;

import java.util.List;

// 관리자: 학교별 학과 목록 추가·수정·숨김 (U4-7). 지우지 않고 숨김 (고른 회원이 있을 수 있어서)
public interface AdminDepartmentService {

    List<SchoolDepartmentAdminResDto> getDepartments(Long schoolId);

    SchoolDepartmentAdminResDto addDepartment(Long schoolId, SchoolDepartmentReqDto dto);

    SchoolDepartmentAdminResDto updateDepartment(Long schoolId, Long departmentId, SchoolDepartmentReqDto dto);
}
