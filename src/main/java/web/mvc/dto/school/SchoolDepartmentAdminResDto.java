package web.mvc.dto.school;

import web.mvc.domain.SchoolDepartment;

import java.time.LocalDate;

// 관리자 학과 목록 한 줄 (회원 정보 없음)
public record SchoolDepartmentAdminResDto(Long departmentId, String departmentName, String source, boolean hidden,
                                          String academyMajorCode, LocalDate lastSeenDate) {

    public static SchoolDepartmentAdminResDto of(SchoolDepartment d) {
        return new SchoolDepartmentAdminResDto(d.getSchoolDepartmentId(), d.getDepartmentName(), d.getSource(), d.isHidden(),
                d.getAcademyMajorCode(), d.getLastSeenDate());
    }
}
