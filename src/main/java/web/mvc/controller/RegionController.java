package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import web.mvc.dto.region.RegionResDto;
import web.mvc.service.RegionService;

import java.util.List;

// 활동 지역 목록 (누구나, 가입 화면에서 사용)
@RestController
@RequiredArgsConstructor
@RequestMapping("/regions")
public class RegionController {

    private final RegionService regionService;

    @GetMapping
    public ResponseEntity<List<RegionResDto>> getAllRegions() {
        return ResponseEntity.ok(regionService.getAllRegions());
    }
}
