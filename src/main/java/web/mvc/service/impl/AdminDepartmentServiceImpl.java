package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.School;
import web.mvc.domain.SchoolDepartment;
import web.mvc.domain.SchoolDepartmentAlias;
import web.mvc.dto.school.SchoolDepartmentAdminResDto;
import web.mvc.dto.school.SchoolDepartmentReqDto;
import web.mvc.exception.MemberException;
import web.mvc.repository.SchoolDepartmentAliasRepository;
import web.mvc.repository.SchoolDepartmentRepository;
import web.mvc.repository.SchoolRepository;
import web.mvc.service.AdminDepartmentService;
import web.mvc.service.TimetableCatalogService;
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
    private final SchoolDepartmentAliasRepository aliasRepository;
    private final TimetableCatalogService timetableCatalogService;
    private final MeetingDepartmentKeys meetingDepartmentKeys;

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
        SchoolDepartmentAdminResDto res = SchoolDepartmentAdminResDto.of(departmentRepository.saveAndFlush(d));
        keysChanged(schoolId);      // 같은 이름을 직접 입력한 회원이 이 학과로 묶임
        return res;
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
        boolean renamed = dto.getDepartmentName() != null;
        if (dto.getHidden() != null) d.setHidden(dto.getHidden());
        d.setModDate(LocalDateTime.now(clock));
        SchoolDepartmentAdminResDto res = SchoolDepartmentAdminResDto.of(departmentRepository.saveAndFlush(d));
        if (renamed) keysChanged(schoolId);    // 숨김은 비교값을 바꾸지 않음 (목록에서만 빠짐)
        return res;
    }

    @Override
    public SchoolDepartmentAdminResDto merge(Long schoolId, Long departmentId, SchoolDepartmentReqDto dto) {
        school(schoolId);
        SchoolDepartment target = departmentRepository.findBySchoolDepartmentIdAndSchoolSchoolId(departmentId, schoolId)
                .orElseThrow(() -> new MemberException("학과를 찾을 수 없어요.", HttpStatus.NOT_FOUND));
        if (aliasRepository.findBySchoolIdAndAliasKey(schoolId, target.getNameKey()).isPresent()) {
            throw new MemberException("이미 다른 학과로 합친 학과예요. 합친 쪽 학과로 합쳐 주세요.");
        }
        SchoolDepartment from = null;
        String key;
        if (dto.getMergeDepartmentId() != null) {
            from = departmentRepository.findBySchoolDepartmentIdAndSchoolSchoolId(dto.getMergeDepartmentId(), schoolId)
                    .orElseThrow(() -> new MemberException("합칠 학과를 찾을 수 없어요.", HttpStatus.NOT_FOUND));
            key = from.getNameKey();
        } else {
            key = DepartmentKey.of(dto.getMergeName());
            if (key == null) throw new MemberException("합칠 학과 이름을 입력해 주세요.");
            from = departmentRepository.findBySchoolSchoolIdAndNameKey(schoolId, key).orElse(null);   // 목록에 있는 이름이면 그 학과를 합침
        }
        if (key.equals(target.getNameKey())) throw new MemberException("같은 학과예요.");
        LocalDateTime now = LocalDateTime.now(clock);
        SchoolDepartmentAlias alias = aliasRepository.findBySchoolIdAndAliasKey(schoolId, key).orElseGet(SchoolDepartmentAlias::new);
        alias.setSchoolId(schoolId);
        alias.setAliasKey(key);
        alias.setSchoolDepartmentId(target.getSchoolDepartmentId());
        if (alias.getRegDate() == null) alias.setRegDate(now);
        aliasRepository.saveAndFlush(alias);
        if (from != null) {
            // 합친 학과를 가리키던 별칭도 이 학과로 (한 단계만 따라가게)
            for (SchoolDepartmentAlias a : aliasRepository.findBySchoolIdAndSchoolDepartmentId(schoolId, from.getSchoolDepartmentId())) {
                a.setSchoolDepartmentId(target.getSchoolDepartmentId());
            }
            from.setHidden(true);
            from.setModDate(now);
        }
        aliasRepository.flush();
        keysChanged(schoolId);
        return SchoolDepartmentAdminResDto.of(target);
    }

    // 비교값이 바뀌었을 수 있음 → 과목 목록 표시·짝 찾는 중인 과팅 신청 다시 계산
    private void keysChanged(Long schoolId) {
        departmentRepository.flush();
        timetableCatalogService.onDepartmentKeysChanged(schoolId);
        meetingDepartmentKeys.refresh(schoolId, false);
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
