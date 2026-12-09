package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.grade.CourseGradeReqDto;
import web.mvc.dto.grade.GradeResDto;
import web.mvc.dto.grade.GradeSettingReqDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.GradeService;

// 학점 계산기 (U4-3, 로그인 필요, 나만 보기). 성적을 바꾸면 다시 계산한 전체 결과를 돌려줌
@RestController
@RequiredArgsConstructor
public class GradeController {

    private final GradeService gradeService;

    @GetMapping("/grades")
    public ResponseEntity<GradeResDto> getGrades(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(gradeService.getGrades(memberDetails.getMember().getMemberNo()));
    }

    @PutMapping("/grades/settings")
    public ResponseEntity<GradeResDto> updateSetting(@RequestBody GradeSettingReqDto dto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(gradeService.updateSetting(memberDetails.getMember().getMemberNo(), dto));
    }

    // 성적만 바꿈 (시간대는 그대로)
    @PutMapping("/timetables/courses/{courseId}/grade")
    public ResponseEntity<GradeResDto> updateCourseGrade(@PathVariable Long courseId, @RequestBody CourseGradeReqDto dto,
                                                         @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(gradeService.updateCourseGrade(memberDetails.getMember().getMemberNo(), courseId, dto));
    }
}
