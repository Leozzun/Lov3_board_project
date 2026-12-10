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
import web.mvc.dto.school.SchoolRequestHandleReqDto;
import web.mvc.dto.school.SchoolRequestResDto;
import web.mvc.domain.SchoolDomainRequest;
import web.mvc.repository.SchoolDomainRequestRepository;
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
    private final SchoolDomainRequestRepository schoolDomainRequestRepository;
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
        if (dto.getMeetingEnabled() != null) {
            school.setMeetingEnabled(dto.getMeetingEnabled());
        }
        if (dto.getGooglePlaceId() != null) {
            String placeId = dto.getGooglePlaceId().strip();
            if (!placeId.isEmpty() && !placeId.matches("^[A-Za-z0-9_\\-]{10,255}$")) {
                throw new MemberException("Google 장소 ID 형식이 아니에요.", HttpStatus.BAD_REQUEST);
            }
            school.setGooglePlaceId(placeId.isEmpty() ? null : placeId);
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
        // 이 도메인으로 들어온 추가 요청은 처리된 것으로 (직접 추가해도 요청 목록에서 빠짐)
        schoolDomainRequestRepository.handle(domain, SchoolDomainRequest.STATUS_LINKED, LocalDateTime.now(clock));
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

    @Override
    @Transactional(readOnly = true)
    public List<SchoolRequestResDto> getRequests() {
        return schoolDomainRequestRepository.findPendingSummary();
    }

    @Override
    public SchoolAdminResDto linkRequest(SchoolRequestHandleReqDto dto) {
        if (dto.getSchoolId() == null) throw new MemberException("연결할 학교를 골라 주세요.");
        return addDomain(dto.getSchoolId(), domainReq(dto));      // 요청은 addDomain에서 LINKED로
    }

    @Override
    public SchoolAdminResDto createFromRequest(SchoolRequestHandleReqDto dto) {
        SchoolReqDto schoolReq = new SchoolReqDto();
        schoolReq.setSchoolName(dto.getSchoolName());
        schoolReq.setRegionId(dto.getRegionId());
        SchoolAdminResDto created = addSchool(schoolReq);
        // 도메인을 붙이기 전에 CREATED로 (addDomain은 남은 요청을 LINKED로 바꿈). 도메인이 잘못되면 트랜잭션 전체가 취소됨
        schoolDomainRequestRepository.handle(requestDomain(dto.getDomain()), SchoolDomainRequest.STATUS_CREATED, LocalDateTime.now(clock));
        return addDomain(created.getSchoolId(), domainReq(dto));
    }

    @Override
    public void ignoreRequest(String domain) {
        if (schoolDomainRequestRepository.handle(requestDomain(domain), SchoolDomainRequest.STATUS_IGNORED, LocalDateTime.now(clock)) == 0) {
            throw new MemberException("처리할 요청이 없어요.", HttpStatus.NOT_FOUND);
        }
    }

    private SchoolDomainReqDto domainReq(SchoolRequestHandleReqDto dto) {
        SchoolDomainReqDto d = new SchoolDomainReqDto();
        d.setDomain(dto.getDomain());
        d.setIncludeSubdomains(dto.getIncludeSubdomains());
        return d;
    }

    private String requestDomain(String domain) {
        return domain == null ? "" : domain.strip().toLowerCase(Locale.ROOT);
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
