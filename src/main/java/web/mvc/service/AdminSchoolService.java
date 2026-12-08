package web.mvc.service;

import web.mvc.dto.school.SchoolAdminResDto;
import web.mvc.dto.school.SchoolDomainReqDto;
import web.mvc.dto.school.SchoolReqDto;
import web.mvc.dto.school.SchoolRequestHandleReqDto;
import web.mvc.dto.school.SchoolRequestResDto;

import java.util.List;

public interface AdminSchoolService {

    List<SchoolAdminResDto> getSchools();

    SchoolAdminResDto addSchool(SchoolReqDto dto);

    SchoolAdminResDto updateSchool(Long schoolId, SchoolReqDto dto);

    SchoolAdminResDto addDomain(Long schoolId, SchoolDomainReqDto dto);

    SchoolAdminResDto deleteDomain(Long schoolId, Long domainId);

    // 우리 학교 추가 요청 (처리 전, 도메인별)
    List<SchoolRequestResDto> getRequests();

    SchoolAdminResDto linkRequest(SchoolRequestHandleReqDto dto);

    SchoolAdminResDto createFromRequest(SchoolRequestHandleReqDto dto);

    void ignoreRequest(String domain);
}
