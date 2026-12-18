package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.School;
import web.mvc.domain.SchoolDepartment;
import web.mvc.dto.school.SchoolDepartmentAdminResDto;
import web.mvc.dto.school.SchoolDepartmentReqDto;
import web.mvc.exception.MemberException;
import web.mvc.repository.SchoolDepartmentRepository;
import web.mvc.repository.SchoolRepository;
import web.mvc.service.AdminDepartmentService;
import web.mvc.util.DepartmentKey;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 관리자 학과 목록 (U4-7, SPEC 2-4)
 * - 학교 안에서 비교값(DepartmentKey: 공백·대소문자·끝의 과/부/전공 무시)이 같으면 같은 학과 → 409에 기존 이름을 알려 줌
 * - 숨김 = 회원 목록·검색에서 뺌. 지우지 않음 (그 학과를 고른 회원이 있을 수 있어서)
 * - 관리자가 추가한 것은 source ADMIN (매년 공공데이터로 갱신해도 지우지 않음)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminDepartmentServiceImpl implements AdminDepartmentService {

    static final int NAME_MAX = 50;      // school_department.department_name

    private final SchoolRepository schoolRepository;
    private final SchoolDepartmentRepository departmentRepository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<SchoolDepartmentAdminResDto> getDepartments(Long schoolId) {
        school(schoolId);
        return departmentRepository.findBySchoolSchoolIdOrderByDepartmentNameAsc(schoolId).stream().map(SchoolDepartmentAdminResDto::of).toList();
    }

    @Override
    public SchoolDepartmentAdminResDto addDepartment(Long schoolId, SchoolDepartmentReqDto dto) {
        School school = school(schoolId);
        String name = checkName(dto.getDepartmentName());
        String key = DepartmentKey.of(name);
        departmentRepository.findBySchoolSchoolIdAndNameKey(schoolId, key).ifPresent(d -> { throw duplicate(d); });
        LocalDateTime now = LocalDateTime.now(clock);
        SchoolDepartment d = new SchoolDepartment();
        d.setSchool(school);
        d.setDepartmentName(name);
        d.setNameKey(key);
        d.setSource(SchoolDepartment.SOURCE_ADMIN);
        d.setHidden(Boolean.TRUE.equals(dto.getHidden()));
        d.setRegDate(now);
        d.setModDate(now);
        return SchoolDepartmentAdminResDto.of(departmentRepository.saveAndFlush(d));
    }

    @Override
    public SchoolDepartmentAdminResDto updateDepartment(Long schoolId, Long departmentId, SchoolDepartmentReqDto dto) {
        school(schoolId);
        SchoolDepartment d = departmentRepository.findBySchoolDepartmentIdAndSchoolSchoolId(departmentId, schoolId)
                .orElseThrow(() -> new MemberException("학과를 찾을 수 없어요.", HttpStatus.NOT_FOUND));
        if (dto.getDepartmentName() != null) {
            String name = checkName(dto.getDepartmentName());
            String key = DepartmentKey.of(name);
            departmentRepository.findBySchoolSchoolIdAndNameKey(schoolId, key)
                    .filter(other -> !other.getSchoolDepartmentId().equals(departmentId))
                    .ifPresent(other -> { throw duplicate(other); });
            d.setDepartmentName(name);
            d.setNameKey(key);
        }
        if (dto.getHidden() != null) d.setHidden(dto.getHidden());
        d.setModDate(LocalDateTime.now(clock));
        return SchoolDepartmentAdminResDto.of(departmentRepository.saveAndFlush(d));
    }

    private School school(Long schoolId) {
        return schoolRepository.findById(schoolId).orElseThrow(() -> new MemberException("학교를 찾을 수 없어요.", HttpStatus.NOT_FOUND));
    }

    // 앞뒤 공백을 떼고, 안의 연속 공백은 하나로
    static String checkName(String raw) {
        String name = raw == null ? "" : raw.strip().replaceAll("\\s+", " ");
        if (name.isEmpty() || DepartmentKey.of(name) == null) throw new MemberException("학과 이름을 입력해 주세요.");
        if (name.length() > NAME_MAX) throw new MemberException("학과 이름은 " + NAME_MAX + "자까지예요.");
        return name;
    }

    private static MemberException duplicate(SchoolDepartment existing) {
        return new MemberException("이미 있는 학과예요: " + existing.getDepartmentName() + (existing.isHidden() ? " (숨김)" : ""), HttpStatus.CONFLICT);
    }
}
