package web.mvc.service;

import web.mvc.dto.school.SchoolDepartmentAdminResDto;
import web.mvc.dto.school.SchoolDepartmentFreeTextResDto;
import web.mvc.dto.school.SchoolDepartmentMergeResDto;
import web.mvc.dto.school.SchoolDepartmentReqDto;

import java.util.List;

// 관리자: 학교별 학과 목록 추가·수정·숨김 (U4-7). 지우지 않고 숨김 (고른 회원이 있을 수 있어서)
public interface AdminDepartmentService {

    List<SchoolDepartmentAdminResDto> getDepartments(Long schoolId);

    SchoolDepartmentAdminResDto addDepartment(Long schoolId, SchoolDepartmentReqDto dto);

    SchoolDepartmentAdminResDto updateDepartment(Long schoolId, Long departmentId, SchoolDepartmentReqDto dto);

    // 합치기: 직접 입력된 이름(mergeName)이나 목록의 다른 학과(mergeDepartmentId)를 이 학과로 봄. 목록 학과를 합치면 그 학과는 숨김
    // 그 뒤 비교값이 바뀐 회원의 과목 목록 표시·짝 찾는 중인 과팅 신청을 다시 계산
    SchoolDepartmentMergeResDto merge(Long schoolId, Long departmentId, SchoolDepartmentReqDto dto);

    // 합치기 화면: 목록 학과로 묶이지 않는 직접 입력 학과(회원 수 많은 순)와 비슷한 목록 학과 후보
    List<SchoolDepartmentFreeTextResDto> getFreeTextDepartments(Long schoolId);
}
