package web.mvc.dto.school;

import lombok.Getter;
import web.mvc.domain.School;

import java.util.List;

// 관리자 학교 관리: 학교 + 지역 + 도메인 + 인증 회원 수
@Getter
public class SchoolAdminResDto {

    private final Long schoolId;
    private final String schoolName;
    private final Long regionId;
    private final String regionName;
    private final boolean active;
    private final boolean meetingEnabled;
    private final String googlePlaceId;    // 학교 위치 place_id (U5-3). 이름·주소는 저장하지 않음 → 화면은 지도 링크
    private final long memberCount;
    private final List<Domain> domains;

    public SchoolAdminResDto(School school, long memberCount) {
        this.schoolId = school.getSchoolId();
        this.schoolName = school.getSchoolName();
        this.regionId = school.getRegion().getRegionId();
        this.regionName = school.getRegion().getDisplayName();
        this.active = school.isActive();
        this.meetingEnabled = school.isMeetingEnabled();
        this.googlePlaceId = school.getGooglePlaceId();
        this.memberCount = memberCount;
        this.domains = school.getDomains().stream()
                .map(d -> new Domain(d.getSchoolDomainId(), d.getDomain(), d.isIncludeSubdomains())).toList();
    }

    public record Domain(Long domainId, String domain, boolean includeSubdomains) {
    }
}
