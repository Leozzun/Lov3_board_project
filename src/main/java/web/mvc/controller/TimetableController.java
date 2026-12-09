package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.timetable.CourseReqDto;
import web.mvc.dto.timetable.CourseResDto;
import web.mvc.dto.timetable.FreeTimeResDto;
import web.mvc.dto.timetable.SemesterListResDto;
import web.mvc.dto.timetable.SemesterResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.FreeTimeService;
import web.mvc.service.TimetableService;

// 시간표 (U4-1, 로그인 필요, 나만 보기). 학기 = 연도 + SPRING(1학기)·SUMMER(여름)·FALL(2학기)·WINTER(겨울)
@RestController
@RequestMapping("/timetables")
@RequiredArgsConstructor
public class TimetableController {

    private final TimetableService timetableService;
    private final FreeTimeService freeTimeService;

    // 내 학기 목록 + 날짜로 정한 기본 학기
    @GetMapping
    public ResponseEntity<SemesterListResDto> getSemesters(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableService.getSemesters(memberDetails.getMember().getMemberNo()));
    }

    @GetMapping("/{year}/{term}")
    public ResponseEntity<SemesterResDto> getSemester(@PathVariable int year, @PathVariable String term,
                                                      @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableService.getSemester(memberDetails.getMember().getMemberNo(), year, term));
    }

    // 내 빈 시간 (U4-2, 30분 칸). 남의 빈 시간을 보는 API는 없음
    @GetMapping("/{year}/{term}/free")
    public ResponseEntity<FreeTimeResDto> getFreeTime(@PathVariable int year, @PathVariable String term,
                                                      @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(freeTimeService.freeTimeOf(memberDetails.getMember().getMemberNo(), year, term));
    }

    @PostMapping("/{year}/{term}/courses")
    public ResponseEntity<CourseResDto> addCourse(@PathVariable int year, @PathVariable String term, @RequestBody CourseReqDto dto,
                                                  @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(timetableService.addCourse(memberDetails.getMember().getMemberNo(), year, term, dto));
    }

    @PutMapping("/courses/{courseId}")
    public ResponseEntity<CourseResDto> updateCourse(@PathVariable Long courseId, @RequestBody CourseReqDto dto,
                                                     @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableService.updateCourse(memberDetails.getMember().getMemberNo(), courseId, dto));
    }

    @DeleteMapping("/courses/{courseId}")
    public ResponseEntity<Void> deleteCourse(@PathVariable Long courseId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        timetableService.deleteCourse(memberDetails.getMember().getMemberNo(), courseId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{year}/{term}")
    public ResponseEntity<Void> deleteSemester(@PathVariable int year, @PathVariable String term,
                                               @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        timetableService.deleteSemester(memberDetails.getMember().getMemberNo(), year, term);
        return ResponseEntity.noContent().build();
    }
}
