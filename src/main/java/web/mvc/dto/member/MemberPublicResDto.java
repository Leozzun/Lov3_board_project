package web.mvc.dto.member;

import lombok.Getter;

import java.util.List;
import web.mvc.domain.Member;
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
    private String headline;       // 한 줄 메시지, 공개
    private boolean verified;      // 배지 = 학교 인증 여부, 공개 (U2: 본인확인 배지에서 바뀜)
    private String schoolName;     // 인증한 학교 이름 (배지 툴팁 "○○대학교 인증"). 익명 글(U3)은 작성자 정보 자체를 내보내지 않음
    private boolean withdrawn;     // 탈퇴한 회원이면 true (탈퇴 시 게시글은 삭제되므로 앞으로 만들 댓글 작성자 표시용)

    public MemberPublicResDto(Member member) {
        this.memberNo = member.getMemberNo();
        this.withdrawn = Member.STATUS_WITHDRAWN.equals(member.getStatus());
        this.name = withdrawn ? WITHDRAWN_NAME : member.getName();
        this.gender = withdrawn ? null : member.getGender();
        this.age = withdrawn ? null : AgeUtil.age(member.getBirthDate());
        this.headline = withdrawn ? null : member.getHeadline();
        this.verified = !withdrawn && member.isSchoolVerified();
        this.schoolName = verified ? member.getSchool().getSchoolName() : null;
    }
}
