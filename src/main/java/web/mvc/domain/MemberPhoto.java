package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 회원 사진 (최대 6장, sortOrder 0 = 대표 사진)
@Entity
@Table(name = "member_photo")
@Getter @Setter @NoArgsConstructor
public class MemberPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "photo_id")
    private Long photoId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no", nullable = false)
    private Member member;

    @Column(name = "image_key", nullable = false)
    private String imageKey;       // S3 키 (profile/UUID.jpg, 기존 사진은 legacy/파일명)

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
