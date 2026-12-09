package web.mvc.service;

import web.mvc.dto.grade.CourseGradeReqDto;
import web.mvc.dto.grade.GradeResDto;
import web.mvc.dto.grade.GradeSettingReqDto;

// 학점 계산기 (U4-3, SPEC 7-4). 성적은 나만 보기: 이 서비스 응답에서만 내보내고 공개 프로필·게시판·미팅 매칭에는 쓰지 않음
public interface GradeService {

    GradeResDto getGrades(Long memberNo);

    GradeResDto updateSetting(Long memberNo, GradeSettingReqDto dto);

    GradeResDto updateCourseGrade(Long memberNo, Long courseId, CourseGradeReqDto dto);

    // 탈퇴 시 설정 삭제 (과목·성적은 시간표 삭제로 같이 지워짐)
    void onWithdraw(Long memberNo);
}
