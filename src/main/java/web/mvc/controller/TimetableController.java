package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.timetable.CourseBatchReqDto;
import web.mvc.dto.timetable.CourseReqDto;
import web.mvc.dto.timetable.ParseTextReqDto;
import web.mvc.dto.timetable.ParseTextResDto;
import web.mvc.dto.timetable.ParseUsageResDto;
import web.mvc.dto.timetable.PhotoUsageResDto;
import org.springframework.web.multipart.MultipartFile;
import web.mvc.exception.TimetableException;
import java.io.IOException;
import web.mvc.dto.timetable.CourseResDto;
import web.mvc.dto.timetable.FreeTimeResDto;
import web.mvc.dto.timetable.SemesterListResDto;
import web.mvc.dto.timetable.SemesterResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.FreeTimeService;
import web.mvc.service.TimetableParseService;
import web.mvc.service.TimetableService;

// 시간표 (U4-1, 로그인 필요, 나만 보기). 학기 = 연도 + SPRING(1학기)·SUMMER(여름)·FALL(2학기)·WINTER(겨울)
@RestController
@RequestMapping("/timetables")
@RequiredArgsConstructor
public class TimetableController {

    private final TimetableService timetableService;
    private final FreeTimeService freeTimeService;
    private final TimetableParseService timetableParseService;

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

    // 여러 과목 한 번에 (U4-4 AI 미리보기 저장, 전부 저장되거나 전부 안 됨)
    @PostMapping("/{year}/{term}/courses/batch")
    public ResponseEntity<SemesterResDto> addCourses(@PathVariable int year, @PathVariable String term, @RequestBody CourseBatchReqDto dto,
                                                     @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(timetableService.addCourses(memberDetails.getMember().getMemberNo(), year, term, dto.getSource(), dto.getCourses()));
    }

    // 시간표 글 붙여넣기 → AI 초안 (U4-4, 저장 안 함). 회원당 하루 10번, 10~3000자
    @PostMapping("/parse-text")
    public ResponseEntity<ParseTextResDto> parseText(@RequestBody ParseTextReqDto dto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableParseService.parseText(memberDetails.getMember().getMemberNo(), dto.getText()));
    }

    @GetMapping("/parse-text/usage")
    public ResponseEntity<ParseUsageResDto> parseUsage(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableParseService.usage(memberDetails.getMember().getMemberNo()));
    }

    // 시간표 사진 → AI 초안 (U4-5, 저장 안 함, 사진은 메모리에서만). 회원당 하루 3번, 처음 한 번 동의 필요
    @PostMapping("/parse-image")
    public ResponseEntity<ParseTextResDto> parseImage(@RequestParam("image") MultipartFile image, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        byte[] bytes;
        try {
            bytes = image.getBytes();
        } catch (IOException e) {
            throw new TimetableException("사진을 읽을 수 없어요.");
        }
        return ResponseEntity.ok(timetableParseService.parseImage(memberDetails.getMember().getMemberNo(), bytes));
    }

    @GetMapping("/parse-image/usage")
    public ResponseEntity<PhotoUsageResDto> photoUsage(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableParseService.photoUsage(memberDetails.getMember().getMemberNo()));
    }

    // 시간표 사진 AI 인식 동의 (처음 한 번 기록, 이미 있으면 그대로)
    @PostMapping("/parse-image/consent")
    public ResponseEntity<Void> consentPhoto(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        timetableParseService.consentPhoto(memberDetails.getMember().getMemberNo());
        return ResponseEntity.noContent().build();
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
