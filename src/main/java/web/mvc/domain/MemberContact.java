package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;
import web.mvc.crypto.ContactEncryptConverter;

import java.time.LocalDateTime;

// 회원 연락처 (본인만 조회. 상대에게 공개는 5·6장에서 확인 후). DB에는 암호문으로 저장
@Entity
@Table(name = "member_contact")
@Getter @Setter @NoArgsConstructor
public class MemberContact {

    public static final String REVEAL_KAKAO = "KAKAO";
    public static final String REVEAL_INSTAGRAM = "INSTAGRAM";

    @Id
    @Column(name = "member_no")
    private Long memberNo;

    @Convert(converter = ContactEncryptConverter.class)
    @Column(name = "kakao_id")
    private String kakaoId;          // 소문자, 4~20자

    @Convert(converter = ContactEncryptConverter.class)
    @Column(name = "instagram_id")
    private String instagramId;      // @ 없이 소문자, 1~30자

    @Column(name = "reveal_type", nullable = false, length = 20)
    private String revealType;       // 기본으로 공개할 연락처

    @UpdateTimestamp
    @Column(name = "update_date")
    private LocalDateTime updateDate;
}
