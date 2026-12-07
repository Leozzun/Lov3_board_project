package web.mvc.dto.member;

import lombok.Getter;
import web.mvc.domain.Member;
import web.mvc.domain.TasteTag;

import java.util.List;

// 로그인한 사용자에게 보이는 다른 회원의 프로필
// 공개 프로필 + 사진(최대 6장), 자기소개 (이메일, 로그인 ID, 사진 키는 넣지 않음)
@Getter
public class MemberProfileResDto extends MemberPublicResDto {

    private String profileImg;     // 대표 사진 서명 URL (= photos 첫 번째, 1시간 유효)
    private List<String> photos;   // 사진 서명 URL, 대표 사진부터 순서대로
    private String introduce;
    private List<String> tags;     // 취향 태그 이름 (숨긴 태그 제외)

    public MemberProfileResDto(Member member, List<String> photoUrls) {
        super(member);
        this.photos = photoUrls;
        this.profileImg = photoUrls.isEmpty() ? null : photoUrls.get(0);
        this.introduce = member.getIntroduce();
        this.tags = member.getActiveTags().stream().map(TasteTag::getName).toList();
    }
}
