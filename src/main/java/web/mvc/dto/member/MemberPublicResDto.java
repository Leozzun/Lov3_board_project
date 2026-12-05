package web.mvc.dto.member;

import lombok.Getter;
import web.mvc.domain.Member;

// 다른 회원에게 보이는 프로필 (비로그인 사용자도 볼 수 있음)
// 이메일, 로그인 ID, 사진, 자기소개는 넣지 않음
@Getter
public class MemberPublicResDto {

    private Long memberNo;
    private String name;
    private String gender;
    private Integer age;

    public MemberPublicResDto(Member member) {
        this.memberNo = member.getMemberNo();
        this.name = member.getName();
        this.gender = member.getGender();
        this.age = member.getAge();
    }
}
