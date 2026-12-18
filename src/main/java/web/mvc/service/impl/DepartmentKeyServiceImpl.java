package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.SchoolDepartment;
import web.mvc.repository.SchoolDepartmentAliasRepository;
import web.mvc.repository.SchoolDepartmentRepository;
import web.mvc.service.DepartmentKeyService;
import web.mvc.util.DepartmentKey;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DepartmentKeyServiceImpl implements DepartmentKeyService {

    private final SchoolDepartmentRepository departmentRepository;
    private final SchoolDepartmentAliasRepository aliasRepository;

    @Override
    public String keyOf(Long schoolId, Long departmentId, String departmentName) {
        if (schoolId == null) return DepartmentKey.of(departmentName);
        Optional<SchoolDepartment> picked = departmentId == null ? Optional.empty()
                : departmentRepository.findBySchoolDepartmentIdAndSchoolSchoolId(departmentId, schoolId);
        String nameKey = picked.map(SchoolDepartment::getNameKey).orElseGet(() -> DepartmentKey.of(departmentName));
        if (nameKey == null) return null;
        // 합친 학과면 합친 쪽으로 (번호로 고른 학과도 같은 별칭을 따름)
        Optional<Long> merged = aliasRepository.findBySchoolIdAndAliasKey(schoolId, nameKey).map(a -> a.getSchoolDepartmentId());
        if (merged.isPresent()) return LIST_PREFIX + merged.get();
        if (picked.isPresent()) return LIST_PREFIX + picked.get().getSchoolDepartmentId();
        return departmentRepository.findBySchoolSchoolIdAndNameKey(schoolId, nameKey)
                .map(d -> LIST_PREFIX + d.getSchoolDepartmentId())
                .orElse(nameKey);
    }
}
