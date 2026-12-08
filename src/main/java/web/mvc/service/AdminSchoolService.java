package web.mvc.service;

import web.mvc.dto.school.SchoolAdminResDto;
import web.mvc.dto.school.SchoolDomainReqDto;
import web.mvc.dto.school.SchoolReqDto;

import java.util.List;

public interface AdminSchoolService {

    List<SchoolAdminResDto> getSchools();

    SchoolAdminResDto addSchool(SchoolReqDto dto);

    SchoolAdminResDto updateSchool(Long schoolId, SchoolReqDto dto);

    SchoolAdminResDto addDomain(Long schoolId, SchoolDomainReqDto dto);

    SchoolAdminResDto deleteDomain(Long schoolId, Long domainId);
}
