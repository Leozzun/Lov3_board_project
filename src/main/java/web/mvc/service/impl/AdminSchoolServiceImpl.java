package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Region;
import web.mvc.domain.School;
import web.mvc.domain.SchoolDomain;
import web.mvc.dto.school.SchoolAdminResDto;
import web.mvc.dto.school.SchoolDomainReqDto;
import web.mvc.dto.school.SchoolReqDto;
import web.mvc.exception.MemberException;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.RegionRepository;
import web.mvc.repository.SchoolDomainRepository;
import web.mvc.repository.SchoolRepository;
import web.mvc.service.AdminSchoolService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 관리자 학교 관리 (UNIV3 U2)
 * - 학교는 지우지 않고 "사용 안 함" (이미 인증한 회원이 있어서). 사용 안 하는 학교 메일로는 새로 인증할 수 없음
 * - 도메인은 추가·삭제. 삭제해도 이미 인증한 회원의 학교는 그대로
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminSchoolServiceImpl implements AdminSchoolService {

    // 소문자 영문·숫자·하이픈 라벨을 점으로 2개 이상 (예: snu.ac.kr, g.shingu.ac.kr)
    private static final Pattern DOMAIN = Pattern.compile("^(?=.{4,100}$)([a-z0-9]([a-z0-9-]*[a-z0-9])?\\.)+[a-z]{2,}$");

    private final SchoolRepository schoolRepository;
    private final SchoolDomainRepository schoolDomainRepository;
    private final RegionRepository regionRepository;
    private final MemberRepository memberRepository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<SchoolAdminResDto> getSchools() {
        return schoolRepository.findAllForAdmin().stream().map(this::toResDto).toList();
    }

    @Override
    public SchoolAdminResDto addSchool(SchoolReqDto dto) {
        String name = checkName(dto.getSchoolName());
        if (schoolRepository.existsBySchoolName(name)) {
            throw new MemberException("이미 있는 학교예요.", HttpStatus.CONFLICT);
        }
        School school = new School();
        school.setSchoolName(name);
        school.setRegion(region(dto.getRegionId()));
        school.setActive(dto.getActive() == null || dto.getActive());
        school.setRegDate(LocalDateTime.now(clock));
        return toResDto(schoolRepository.save(school));
    }

    @Override
    public SchoolAdminResDto updateSchool(Long schoolId, SchoolReqDto dto) {
        School school = school(schoolId);
        if (dto.getSchoolName() != null) {
            String name = checkName(dto.getSchoolName());
            if (schoolRepository.existsBySchoolNameAndSchoolIdNot(name, schoolId)) {
                throw new MemberException("이미 있는 학교예요.", HttpStatus.CONFLICT);
            }
            school.setSchoolName(name);
        }
        if (dto.getRegionId() != null) {
            school.setRegion(region(dto.getRegionId()));
        }
        if (dto.getActive() != null) {
            school.setActive(dto.getActive());
        }
        return toResDto(school);
    }

    @Override
    public SchoolAdminResDto addDomain(Long schoolId, SchoolDomainReqDto dto) {
        School school = school(schoolId);
        String domain = dto.getDomain() == null ? "" : dto.getDomain().strip().toLowerCase(Locale.ROOT);
        if (domain.startsWith("@")) domain = domain.substring(1);
        if (!DOMAIN.matcher(domain).matches()) {
            throw new MemberException("도메인 형식이 올바르지 않아요. (예: snu.ac.kr, @ 없이)");
        }
        if (schoolDomainRepository.existsByDomain(domain)) {
            throw new MemberException("이미 등록된 도메인이에요.", HttpStatus.CONFLICT);
        }
        SchoolDomain d = new SchoolDomain();
        d.setSchool(school);
        d.setDomain(domain);
        d.setIncludeSubdomains(Boolean.TRUE.equals(dto.getIncludeSubdomains()));
        d.setRegDate(LocalDateTime.now(clock));
        school.getDomains().add(schoolDomainRepository.save(d));
        return toResDto(school);
    }

    @Override
    public SchoolAdminResDto deleteDomain(Long schoolId, Long domainId) {
        School school = school(schoolId);
        SchoolDomain d = schoolDomainRepository.findById(domainId)
                .filter(x -> x.getSchool().getSchoolId().equals(schoolId))
                .orElseThrow(() -> new MemberException("도메인을 찾을 수 없어요.", HttpStatus.NOT_FOUND));
        school.getDomains().remove(d);
        schoolDomainRepository.delete(d);
        return toResDto(school);
    }

    private String checkName(String value) {
        String name = value == null ? "" : value.strip();
        if (name.length() < 2 || name.length() > 50) {
            throw new MemberException("학교 이름은 2~50자로 입력해 주세요.");
        }
        return name;
    }

    private Region region(Long regionId) {
        if (regionId == null) throw new MemberException("지역을 골라 주세요.");
        return regionRepository.findById(regionId).orElseThrow(() -> new MemberException("지역이 올바르지 않아요."));
    }

    private School school(Long schoolId) {
        return schoolRepository.findById(schoolId).orElseThrow(() -> new MemberException("학교를 찾을 수 없어요.", HttpStatus.NOT_FOUND));
    }

    private SchoolAdminResDto toResDto(School school) {
        return new SchoolAdminResDto(school, memberRepository.countBySchool_SchoolId(school.getSchoolId()));
    }
}
