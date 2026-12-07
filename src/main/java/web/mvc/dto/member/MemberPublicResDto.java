package web.mvc.dto.member;

import lombok.Getter;

import java.util.Comparator;
import java.util.List;
import web.mvc.domain.Member;
import web.mvc.domain.MemberRegion;
import web.mvc.util.AgeUtil;

// 다른 회원에게 보이는 프로필 (비로그인 사용자도 볼 수 있음)
// 이메일, 로그인 ID, 사진, 자기소개는 넣지 않음
// 탈퇴한 회원이면 이름은 "탈퇴한 사용자", 나머지 프로필은 비움 (DB의 withdrawn_<번호>는 보여주지 않음)
@Getter
public class MemberPublicResDto {

    public static final String WITHDRAWN_NAME = "탈퇴한 사용자";

    private Long memberNo;
    private String name;
    private String gender;
    private Integer age;           // 생년월일로 계산한 만 나이 (생년월일 입력 전이면 null)
    private List<String> regions;  // 활동 지역 이름 ("서울 성동구"), 공개
    private String headline;       // 한 줄 메시지, 공개
    private boolean verified;      // 본인확인 배지, 공개
    private boolean withdrawn;     // 탈퇴한 회원이면 true (탈퇴 시 게시글은 삭제되므로 앞으로 만들 댓글 작성자 표시용)

    public MemberPublicResDto(Member member) {
        this.memberNo = member.getMemberNo();
        this.withdrawn = Member.STATUS_WITHDRAWN.equals(member.getStatus());
        this.name = withdrawn ? WITHDRAWN_NAME : member.getName();
        this.gender = withdrawn ? null : member.getGender();
        this.age = withdrawn ? null : AgeUtil.age(member.getBirthDate());
        this.regions = withdrawn ? List.of() : member.getMemberRegions().stream()
                .map(MemberRegion::getRegion)
                .sorted(Comparator.comparingInt(r -> r.getSortOrder()))
                .map(r -> r.getDisplayName())
                .toList();
        this.headline = withdrawn ? null : member.getHeadline();
        this.verified = !withdrawn && member.getVerifiedDate() != null;
    }
}
