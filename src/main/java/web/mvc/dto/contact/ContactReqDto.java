package web.mvc.dto.contact;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 내 연락처 저장 요청 — 보낸 항목만 수정 (null = 그대로, "" = 지움)
@Getter @Setter @NoArgsConstructor
public class ContactReqDto {

    private String kakaoId;         // 영문·숫자·. _ -, 4~20자 (소문자로 저장)
    private String instagramId;     // @ 없이, 영문·숫자·. _, 1~30자 (소문자로 저장)
    private String revealType;      // KAKAO / INSTAGRAM. 둘 다 있을 때 필수, 하나만 있으면 자동
}
