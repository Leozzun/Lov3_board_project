package web.mvc.dto.member;

import lombok.Getter;
import web.mvc.domain.Member;

import java.time.LocalDateTime;

@Getter
public class MemberResDto {

    private Long memberNo;
    private String id;
    private String name;
    private String email;
    private String profileImg;         // 화면 표시용 서명 URL (1시간 유효)
    private String profileImgKey;      // 수정 폼용 S3 키 (본인 정보 수정 시 이 값을 그대로 보냄)
    private String gender;
    private Integer age;
    private String introduce;
    private String role;
    private LocalDateTime regDate;

    public MemberResDto(Member member, String profileImgUrl) {
        this.memberNo = member.getMemberNo();
        this.id = member.getId();
        this.name = member.getName();
        this.email = member.getEmail();
        this.profileImg = profileImgUrl;
        this.profileImgKey = member.getProfileImg();
        this.gender = member.getGender();
        this.age = member.getAge();
        this.introduce = member.getIntroduce();
        this.role = member.getRole();
        this.regDate = member.getRegDate();
    }
}
