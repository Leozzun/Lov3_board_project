package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 회원이 고른 취향 태그 (회원당 최대 5개)
@Entity
@Table(name = "member_taste_tag")
@Getter @Setter @NoArgsConstructor
public class MemberTasteTag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_taste_tag_id")
    private Long memberTasteTagId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tag_id", nullable = false)
    private TasteTag tag;
}
