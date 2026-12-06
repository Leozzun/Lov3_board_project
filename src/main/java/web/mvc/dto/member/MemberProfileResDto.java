package web.mvc.dto.member;

import lombok.Getter;
import web.mvc.domain.Member;

// 로그인한 사용자에게 보이는 다른 회원의 프로필
// 공개 프로필 + 사진, 자기소개 (이메일, 로그인 ID는 넣지 않음)
@Getter
public class MemberProfileResDto extends MemberPublicResDto {

    private String profileImg;     // 서명 URL (1시간 유효)
    private String introduce;

    public MemberProfileResDto(Member member, String profileImgUrl) {
        super(member);
        this.profileImg = profileImgUrl;
        this.introduce = member.getIntroduce();
    }
}
