package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.timetable.AdminCatalogHideReqDto;
import web.mvc.dto.timetable.AdminTimetableReqDto;
import web.mvc.dto.timetable.AdminTimetableResDto;
import web.mvc.service.AdminTimetableService;

// 관리자 시간표 탭 (U4-6 5단계). /admin/** 는 ADMIN만 (SecurityConfig). AI 정리는 회원과 같은 /timetables/parse-text를 씀
@RestController
@RequestMapping("/admin/timetables")
@RequiredArgsConstructor
public class AdminTimetableController {

    private final AdminTimetableService adminTimetableService;

    @GetMapping
    public ResponseEntity<AdminTimetableResDto> get(@RequestParam Long schoolId, @RequestParam Integer year, @RequestParam String term,
                                                    @RequestParam(required = false) String department) {
        return ResponseEntity.ok(adminTimetableService.get(schoolId, year, term, department));
    }

    @PostMapping
    public ResponseEntity<AdminTimetableResDto.Entry> create(@RequestBody AdminTimetableReqDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminTimetableService.create(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AdminTimetableResDto.Entry> update(@PathVariable Long id, @RequestBody AdminTimetableReqDto dto) {
        return ResponseEntity.ok(adminTimetableService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        adminTimetableService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/hidden")
    public ResponseEntity<AdminTimetableResDto.Hidden> hide(@RequestBody AdminCatalogHideReqDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminTimetableService.hide(dto));
    }

    @DeleteMapping("/hidden/{id}")
    public ResponseEntity<Void> unhide(@PathVariable Long id) {
        adminTimetableService.unhide(id);
        return ResponseEntity.noContent().build();
    }
}
