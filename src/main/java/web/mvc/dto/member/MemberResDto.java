package web.mvc.dto.member;

import lombok.Getter;
import web.mvc.domain.Member;
import web.mvc.domain.MemberRegion;
import web.mvc.dto.region.RegionResDto;
import web.mvc.dto.tag.TagResDto;
import web.mvc.util.AgeUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Getter
public class MemberResDto {

    private Long memberNo;
    private String id;
    private String name;
    private String email;
    private String profileImg;         // 대표 사진 서명 URL (= photos 첫 번째, 1시간 유효)
    private List<PhotoResDto> photos;  // 사진 (키 + 서명 URL), 대표 사진부터 순서대로
    private String gender;
    private Integer age;               // 생년월일로 계산한 만 나이 (생년월일 입력 전이면 null)
    private LocalDate birthDate;       // 본인·관리자 응답에만 있음
    private String introduce;
    private String headline;           // 한 줄 메시지
    private boolean verified;          // 본인확인 배지
    private LocalDateTime verifiedDate;
    private String wantedDate;         // 원하는 데이트 (본인·관리자 응답에만)
    private List<TagResDto> tags;  // 취향 태그 (숨긴 태그 제외)
    private String role;
    private String status;             // ACTIVE / SUSPENDED / WITHDRAWN (본인·관리자 응답)
    private String statusReason;
    private List<String> onboardingSteps; // 아직 안 한 온보딩 필수 단계 (BIRTH_DATE, GENDER, REGION)
    private LocalDateTime withdrawDate;  // 탈퇴 시각 (관리자 화면)
    private List<RegionResDto> regions;  // 활동 지역 (수정 폼에서 regionId 사용)
    private LocalDateTime regDate;

    public MemberResDto(Member member, List<PhotoResDto> photos) {
        this.memberNo = member.getMemberNo();
        this.id = member.getId();
        this.name = member.getName();
        this.email = member.getEmail();
        this.photos = photos;
        this.profileImg = photos.isEmpty() ? null : photos.get(0).getUrl();
        this.gender = member.getGender();
        this.age = AgeUtil.age(member.getBirthDate());
        this.birthDate = member.getBirthDate();
        this.introduce = member.getIntroduce();
        this.headline = member.getHeadline();
        this.verified = member.getVerifiedDate() != null;
        this.verifiedDate = member.getVerifiedDate();
        this.wantedDate = member.getWantedDate();
        this.tags = member.getActiveTags().stream().map(TagResDto::new).toList();
        this.role = member.getRole();
        this.status = member.getStatus();
        this.statusReason = member.getStatusReason();
        this.onboardingSteps = member.getOnboardingSteps();
        this.withdrawDate = member.getWithdrawDate();
        this.regions = member.getMemberRegions().stream()
                .map(MemberRegion::getRegion)
                .sorted(Comparator.comparingInt(r -> r.getSortOrder()))
                .map(RegionResDto::new)
                .toList();
        this.regDate = member.getRegDate();
    }
}
