package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.timetable.*;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.TimetableBundleService;
import web.mvc.service.TimetableCatalogService;

// 우리 과 시간표·과목 목록 (SPEC 7-6, 로그인 필요): 안내·쓰지 않기 설정, 묶음 목록·미리보기·가져오기. key는 시간표 내용으로 만든 값
@RestController
@RequestMapping("/timetables")
@RequiredArgsConstructor
public class TimetableCatalogController {

    private final TimetableCatalogService timetableCatalogService;
    private final TimetableBundleService timetableBundleService;

    @GetMapping("/catalog/setting")
    public ResponseEntity<CatalogSettingResDto> getSetting(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableCatalogService.getSetting(memberDetails.getMember().getMemberNo()));
    }

    // 안내 띠를 보여 준 때 화면이 부름 (본 시각은 처음 한 번만 기록)
    @PostMapping("/catalog/notice")
    public ResponseEntity<CatalogSettingResDto> seeNotice(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableCatalogService.seeNotice(memberDetails.getMember().getMemberNo()));
    }

    @PutMapping("/catalog/setting")
    public ResponseEntity<CatalogSettingResDto> setExcluded(@RequestBody CatalogSettingReqDto dto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableCatalogService.setExcluded(memberDetails.getMember().getMemberNo(), dto.getExcluded()));
    }

    @GetMapping("/{year}/{term}/catalog/timetables")
    public ResponseEntity<BundleListResDto> getBundles(@PathVariable int year, @PathVariable String term,
                                                       @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableBundleService.getList(memberDetails.getMember().getMemberNo(), year, term));
    }

    @GetMapping("/{year}/{term}/catalog/timetables/{key}")
    public ResponseEntity<BundlePreviewResDto> getBundle(@PathVariable int year, @PathVariable String term, @PathVariable String key,
                                                         @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableBundleService.getPreview(memberDetails.getMember().getMemberNo(), year, term, key));
    }

    @PostMapping("/{year}/{term}/catalog/timetables/{key}/import")
    public ResponseEntity<ImportResDto> importBundle(@PathVariable int year, @PathVariable String term, @PathVariable String key,
                                                     @RequestBody ImportReqDto dto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableBundleService.importTo(memberDetails.getMember().getMemberNo(), year, term, key, dto));
    }
}
