package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// 내 정보 수정 요청 DTO
// 성별·생년월일은 가입 후 수정 불가(관리자만), 이메일은 읽기 전용 → 이 DTO에 없음 (보내도 무시)
@Getter @Setter @NoArgsConstructor
public class MemberReqDto {

    private String name;            // 닉네임 2~10자, 중복 불가
    private String profileImg;      // S3 키 (업로드 API가 준 imageKey)
    private String introduce;
    private List<Long> regionIds;   // 활동 지역 1~3개. 보내지 않으면(null) 그대로

    // 비밀번호 변경 (바꿀 때만 보냄). 현재 비밀번호가 맞아야 변경됨
    private String pwd;             // 새 비밀번호 8~64자, 영문·숫자 포함
    private String currentPwd;
}
