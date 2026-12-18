package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 내 정보 수정 요청 DTO — 보낸 항목만 수정 (null = 그대로, 선택 항목은 "" = 비움)
// 성별·생년월일은 가입 후 수정 불가(관리자만), 이메일은 읽기 전용 → 이 DTO에 없음 (보내도 무시)
// 사진은 PUT /members/my/photos로 따로 저장
@Getter @Setter @NoArgsConstructor
public class MemberReqDto {

    private String name;            // 닉네임 2~10자, 중복 불가
    private String introduce;       // 자기소개 500자
    private String headline;        // 한 줄 메시지 40자
    private String department;      // 학과 50자 (선택, "" = 비움)
    private Long departmentId;      // 학과 목록에서 고른 학과 (U4-7). department와 함께 보냄, 있으면 이름은 목록의 공식 이름으로 저장

    // 비밀번호 변경 (바꿀 때만 보냄). 현재 비밀번호가 맞아야 변경됨
    private String pwd;             // 새 비밀번호 8~64자, 영문·숫자 포함
    private String currentPwd;
}
