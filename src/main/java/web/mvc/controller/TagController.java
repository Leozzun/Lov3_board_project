package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import web.mvc.dto.tag.TagResDto;
import web.mvc.service.TasteTagService;

import java.util.List;

// 취향 태그 목록 (누구나, 프로필·온보딩에서 사용). 관리는 AdminController /admin/tags
@RestController
@RequiredArgsConstructor
@RequestMapping("/tags")
public class TagController {

    private final TasteTagService tasteTagService;

    @GetMapping
    public ResponseEntity<List<TagResDto>> getTags() {
        return ResponseEntity.ok(tasteTagService.getActiveTags());
    }
}
