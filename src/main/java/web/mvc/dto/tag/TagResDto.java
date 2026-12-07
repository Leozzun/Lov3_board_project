package web.mvc.dto.tag;

import lombok.Getter;
import web.mvc.domain.TasteTag;

// 취향 태그 응답 (목록, 내 태그, 관리자 화면)
@Getter
public class TagResDto {

    private Long tagId;
    private String name;
    private int sortOrder;
    private boolean active;     // 관리자 화면에서 숨김 여부 표시 (공개 목록은 active만 나감)

    public TagResDto(TasteTag tag) {
        this.tagId = tag.getTagId();
        this.name = tag.getName();
        this.sortOrder = tag.getSortOrder();
        this.active = tag.isActive();
    }
}
