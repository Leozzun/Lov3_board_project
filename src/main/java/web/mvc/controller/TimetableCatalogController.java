package web.mvc.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.timetable.*;
import web.mvc.exception.TimetableException;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.TimetableBundleService;
import web.mvc.service.TimetableCatalogService;
import web.mvc.service.TimetableCourseCatalogService;
import web.mvc.util.IpRateLimiter;

import java.time.Clock;

// 우리 과 시간표·과목 목록 (SPEC 7-6, 로그인 필요): 안내·쓰지 않기 설정, 우리 과 과목·과목 이름 자동완성, 묶음 목록·미리보기·가져오기. key는 시간표 내용으로 만든 값
@RestController
@RequestMapping("/timetables")
public class TimetableCatalogController {

    private final TimetableCatalogService timetableCatalogService;
    private final TimetableBundleService timetableBundleService;
    private final TimetableCourseCatalogService timetableCourseCatalogService;
    private final IpRateLimiter searchLimiter;      // IP 대신 회원 번호로 셈 (과목 목록과 자동완성을 합쳐서)

    public TimetableCatalogController(TimetableCatalogService timetableCatalogService, TimetableBundleService timetableBundleService,
                                      TimetableCourseCatalogService timetableCourseCatalogService, Clock clock,
                                      @Value("${timetable.catalog.search-per-minute:60}") int searchPerMinute) {
        this.timetableCatalogService = timetableCatalogService;
        this.timetableBundleService = timetableBundleService;
        this.timetableCourseCatalogService = timetableCourseCatalogService;
        this.searchLimiter = new IpRateLimiter(searchPerMinute, clock);
    }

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

    // 우리 과 과목 (같은 학교·학과·학기)
    @GetMapping("/{year}/{term}/catalog/courses")
    public ResponseEntity<CatalogCourseListResDto> getCourses(@PathVariable int year, @PathVariable String term,
                                                              @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableCourseCatalogService.getDepartmentCourses(limited(memberDetails), year, term));
    }

    // 과목 이름 자동완성 (같은 학교·학기, 학과 무관). 2글자부터, 최대 20개. 화면은 입력이 멈춘 뒤에만 부름
    @GetMapping("/{year}/{term}/catalog/courses/search")
    public ResponseEntity<CatalogCourseListResDto> searchCourses(@PathVariable int year, @PathVariable String term, @RequestParam String name,
                                                                 @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableCourseCatalogService.search(limited(memberDetails), year, term, name));
    }

    private Long limited(CustomMemberDetails memberDetails) {
        Long memberNo = memberDetails.getMember().getMemberNo();
        if (!searchLimiter.tryAcquire(String.valueOf(memberNo))) {
            throw new TimetableException("잠시 후 다시 시도해 주세요.", HttpStatus.TOO_MANY_REQUESTS);
        }
        return memberNo;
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
