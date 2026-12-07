package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.TasteTag;
import web.mvc.dto.tag.TagReqDto;
import web.mvc.dto.tag.TagResDto;
import web.mvc.exception.TagException;
import web.mvc.repository.TasteTagRepository;
import web.mvc.service.TasteTagService;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class TasteTagServiceImpl implements TasteTagService {

    private static final int NAME_MAX_LENGTH = 10;

    private final TasteTagRepository tasteTagRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TagResDto> getActiveTags() {
        return tasteTagRepository.findByActiveTrueOrderBySortOrderAsc().stream().map(TagResDto::new).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TagResDto> getAllTags() {
        return tasteTagRepository.findAllByOrderBySortOrderAsc().stream().map(TagResDto::new).toList();
    }

    @Override
    public TagResDto addTag(TagReqDto dto) {
        String name = checkName(dto.getName());
        if (tasteTagRepository.existsByName(name)) {
            throw new TagException("이미 있는 태그예요.");
        }
        TasteTag tag = new TasteTag();
        tag.setName(name);
        tag.setSortOrder(tasteTagRepository.findMaxSortOrder() + 1);
        return new TagResDto(tasteTagRepository.save(tag));
    }

    @Override
    public TagResDto updateTag(Long tagId, TagReqDto dto) {
        TasteTag tag = tasteTagRepository.findById(tagId)
                .orElseThrow(() -> new TagException("태그를 찾을 수 없어요.", HttpStatus.NOT_FOUND));

        if (dto.getName() != null) {
            String name = checkName(dto.getName());
            if (tasteTagRepository.existsByNameAndTagIdNot(name, tagId)) {
                throw new TagException("이미 있는 태그예요.");
            }
            tag.setName(name);
        }
        if (dto.getActive() != null) {
            tag.setActive(dto.getActive());
        }
        return new TagResDto(tag);
    }

    @Override
    public List<TagResDto> reorderTags(List<Long> tagIds) {
        List<TasteTag> tags = tasteTagRepository.findAll();
        if (tagIds == null || tagIds.size() != tags.size() || new HashSet<>(tagIds).size() != tagIds.size()) {
            throw new TagException("전체 태그를 한 번씩 보내 주세요.");
        }
        Map<Long, TasteTag> byId = tags.stream().collect(Collectors.toMap(TasteTag::getTagId, Function.identity()));
        if (!byId.keySet().containsAll(tagIds)) {
            throw new TagException("전체 태그를 한 번씩 보내 주세요.");
        }
        for (int i = 0; i < tagIds.size(); i++) {
            byId.get(tagIds.get(i)).setSortOrder(i + 1);
        }
        return tagIds.stream().map(byId::get).map(TagResDto::new).toList();
    }

    private String checkName(String name) {
        String trimmed = name == null ? "" : name.strip();
        int length = trimmed.codePointCount(0, trimmed.length());
        if (length < 1 || length > NAME_MAX_LENGTH) {
            throw new TagException("태그 이름은 1~" + NAME_MAX_LENGTH + "자로 입력해 주세요.");
        }
        return trimmed;
    }
}
