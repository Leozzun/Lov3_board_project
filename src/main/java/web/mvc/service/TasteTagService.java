package web.mvc.service;

import web.mvc.dto.tag.TagReqDto;
import web.mvc.dto.tag.TagResDto;

import java.util.List;

public interface TasteTagService {

    // 회원이 고를 수 있는 태그 (숨기지 않은 것만, 순서대로)
    List<TagResDto> getActiveTags();

    // ---------- 관리자 ----------

    // 전체 태그 (숨긴 태그 포함)
    List<TagResDto> getAllTags();

    // 추가: 맨 뒤 순서, 보이는 상태
    TagResDto addTag(TagReqDto dto);

    // 이름 변경·숨김·다시 보이기 (보낸 항목만)
    TagResDto updateTag(Long tagId, TagReqDto dto);

    // 순서 변경: 전체 태그 번호를 원하는 순서대로
    List<TagResDto> reorderTags(List<Long> tagIds);
}
