package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.school.SchoolDepartmentAdminResDto;
import web.mvc.dto.school.SchoolDepartmentFreeTextResDto;
import web.mvc.dto.school.SchoolDepartmentMergeResDto;
import web.mvc.dto.school.SchoolDepartmentReqDto;
import web.mvc.service.AdminDepartmentService;

import java.util.List;

// 관리자: 학교별 학과 목록 (U4-7). /admin/**는 SecurityConfig에서 관리자만
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/schools/{schoolId}/departments")
public class AdminDepartmentController {

    private final AdminDepartmentService adminDepartmentService;

    @GetMapping
    public ResponseEntity<List<SchoolDepartmentAdminResDto>> getDepartments(@PathVariable Long schoolId) {
        return ResponseEntity.ok(adminDepartmentService.getDepartments(schoolId));
    }

    @PostMapping
    public ResponseEntity<SchoolDepartmentAdminResDto> addDepartment(@PathVariable Long schoolId, @RequestBody SchoolDepartmentReqDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminDepartmentService.addDepartment(schoolId, dto));
    }

    // 합치기 화면: 목록에 없는 직접 입력 학과 (회원 수 많은 순, 비슷한 목록 학과 후보)
    @GetMapping("/free-text")
    public ResponseEntity<List<SchoolDepartmentFreeTextResDto>> getFreeTextDepartments(@PathVariable Long schoolId) {
        return ResponseEntity.ok(adminDepartmentService.getFreeTextDepartments(schoolId));
    }

    // 합치기: { mergeName } 직접 입력된 이름 또는 { mergeDepartmentId } 목록의 다른 학과 → 이 학과로 봄
    @PostMapping("/{departmentId}/merge")
    public ResponseEntity<SchoolDepartmentMergeResDto> merge(@PathVariable Long schoolId, @PathVariable Long departmentId,
                                                             @RequestBody SchoolDepartmentReqDto dto) {
        return ResponseEntity.ok(adminDepartmentService.merge(schoolId, departmentId, dto));
    }

    // 이름 바꾸기·숨김·숨김 해제 (보낸 값만)
    @PatchMapping("/{departmentId}")
    public ResponseEntity<SchoolDepartmentAdminResDto> updateDepartment(@PathVariable Long schoolId, @PathVariable Long departmentId,
                                                                        @RequestBody SchoolDepartmentReqDto dto) {
        return ResponseEntity.ok(adminDepartmentService.updateDepartment(schoolId, departmentId, dto));
    }
}
