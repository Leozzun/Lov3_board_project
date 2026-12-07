package web.mvc.dto.contact;

import lombok.Getter;
import web.mvc.domain.MemberContact;

// 내 연락처 응답 (본인 전용 API에서만 사용. 회원·관리자 응답 DTO에는 넣지 않음)
@Getter
public class ContactResDto {

    private final String kakaoId;
    private final String instagramId;
    private final String revealType;

    public ContactResDto(MemberContact contact) {
        this.kakaoId = contact == null ? null : contact.getKakaoId();
        this.instagramId = contact == null ? null : contact.getInstagramId();
        this.revealType = contact == null ? null : contact.getRevealType();
    }
}
