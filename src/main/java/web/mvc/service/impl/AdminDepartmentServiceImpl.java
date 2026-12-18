package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.School;
import web.mvc.domain.SchoolDepartment;
import web.mvc.domain.SchoolDepartmentAlias;
import web.mvc.dto.school.SchoolDepartmentAdminResDto;
import web.mvc.dto.school.SchoolDepartmentFreeTextResDto;
import web.mvc.dto.school.SchoolDepartmentMergeResDto;
import web.mvc.dto.school.SchoolDepartmentReqDto;
import web.mvc.exception.MemberException;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.SchoolDepartmentAliasRepository;
import web.mvc.repository.SchoolDepartmentRepository;
import web.mvc.repository.SchoolRepository;
import web.mvc.service.AdminDepartmentService;
import web.mvc.service.DepartmentKeyService;
import web.mvc.service.TimetableCatalogService;
import web.mvc.util.DepartmentSimilarity;
import web.mvc.util.DepartmentKey;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

/**
 * 관리자 학과 목록 (U4-7, SPEC 2-4)
 * - 학교 안에서 비교값(DepartmentKey: 공백·대소문자·끝의 과/부/전공 무시)이 같으면 같은 학과 → 409에 기존 이름을 알려 줌
 * - 숨김 = 회원 목록·검색에서 뺌. 지우지 않음 (그 학과를 고른 회원이 있을 수 있어서)
 * - 관리자가 추가한 것은 source ADMIN (매년 공공데이터로 갱신해도 지우지 않음)
 */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)      // 학과가 바뀌면 회원·모임 행을 잠그고 다시 계산 (잠근 뒤 최신 값을 읽어야 함)
public class AdminDepartmentServiceImpl implements AdminDepartmentService {

    static final int NAME_MAX = 50;      // school_department.department_name
    static final int CANDIDATE_MAX = 3;  // 합치기 화면의 비슷한 학과 후보

    private final SchoolRepository schoolRepository;
    private final SchoolDepartmentRepository departmentRepository;
    private final Clock clock;
    private final SchoolDepartmentAliasRepository aliasRepository;
    private final TimetableCatalogService timetableCatalogService;
    private final MeetingDepartmentKeys meetingDepartmentKeys;
    private final MemberRepository memberRepository;
    private final DepartmentKeyService departmentKeyService;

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
    public SchoolDepartmentMergeResDto merge(Long schoolId, Long departmentId, SchoolDepartmentReqDto dto) {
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
        MeetingDepartmentKeys.Result r = keysChanged(schoolId);
        return new SchoolDepartmentMergeResDto(SchoolDepartmentAdminResDto.of(target), r.changed(), r.matches());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SchoolDepartmentFreeTextResDto> getFreeTextDepartments(Long schoolId) {
        school(schoolId);
        // 비교값이 같은 이름은 한 줄. 목록 학과(이름이 같거나 합친 것)로 묶이는 것은 뺌
        Map<String, Map<String, Long>> groups = new HashMap<>();
        for (String raw : memberRepository.findFreeTextDepartments(schoolId)) {
            String name = raw.strip();
            String key = DepartmentKey.of(name);
            if (key != null) groups.computeIfAbsent(key, k -> new HashMap<>()).merge(name, 1L, Long::sum);
        }
        List<SchoolDepartment> visible = departmentRepository.findBySchoolSchoolIdAndHiddenFalseOrderByDepartmentNameAsc(schoolId);
        List<SchoolDepartmentFreeTextResDto> result = new ArrayList<>();
        for (var g : groups.entrySet()) {
            String key = g.getKey();
            List<String> names = g.getValue().entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .map(Map.Entry::getKey).toList();
            if (departmentKeyService.keyOf(schoolId, null, names.get(0)).startsWith(DepartmentKeyService.LIST_PREFIX)) continue;
            long count = g.getValue().values().stream().mapToLong(Long::longValue).sum();
            List<SchoolDepartmentFreeTextResDto.Candidate> candidates = visible.stream()
                    .map(d -> Map.entry(d, DepartmentSimilarity.score(key, d.getNameKey())))
                    .filter(e -> e.getValue() >= DepartmentSimilarity.CANDIDATE_MIN)
                    .sorted(Comparator.comparing((Map.Entry<SchoolDepartment, Double> e) -> -e.getValue()).thenComparing(e -> e.getKey().getDepartmentName()))
                    .limit(CANDIDATE_MAX)
                    .map(e -> new SchoolDepartmentFreeTextResDto.Candidate(e.getKey().getSchoolDepartmentId(), e.getKey().getDepartmentName()))
                    .toList();
            result.add(new SchoolDepartmentFreeTextResDto(names.get(0), count, names.subList(1, Math.min(names.size(), 4)), candidates));
        }
        result.sort(Comparator.comparingLong(SchoolDepartmentFreeTextResDto::memberCount).reversed().thenComparing(SchoolDepartmentFreeTextResDto::name));
        return result;
    }

    // 비교값이 바뀌었을 수 있음 → 과목 목록 표시·짝 찾는 중인 과팅 신청 다시 계산
    private MeetingDepartmentKeys.Result keysChanged(Long schoolId) {
        departmentRepository.flush();
        timetableCatalogService.onDepartmentKeysChanged(schoolId);
        return meetingDepartmentKeys.refresh(schoolId, false);      // 같은 과가 하나가 되며 인원이 차면 그 자리에서 매칭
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
