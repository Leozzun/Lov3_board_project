package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 취향 태그 (관리자가 관리, 회원은 목록에서 최대 5개 선택). 삭제하지 않고 숨김(active = false)
@Entity
@Table(name = "taste_tag")
@Getter @Setter @NoArgsConstructor
public class TasteTag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tag_id")
    private Long tagId;

    @Column(name = "name", nullable = false, unique = true, length = 20)
    private String name;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "active", nullable = false)
    private boolean active = true;          // false면 목록·프로필에 안 보임 (이미 고른 회원 데이터는 유지)
}
