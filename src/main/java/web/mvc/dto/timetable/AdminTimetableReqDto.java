package web.mvc.dto.timetable;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * 관리자 시간표 등록·수정 (U4-6 5단계, SPEC 7-6)
 * - 등록: schoolId·year·term·department + title이 있으면 묶음("1학년 A반"), 없으면 그 학과의 "과목 목록"에 과목을 더함
 * - 수정: title(묶음만)·courses를 통째로 바꿈. 학교·학기·학과는 안 바뀜
 * 관리자 등록분의 숨김은 항목에 붙음: 수정해서 내용이 바뀌어도 계속 숨기고, 해제해야 다시 보임 (과목은 originKey로 이어 줌)
 * source: MANUAL(기본) 또는 AI_TEXT(글 붙여넣기 AI 정리). 통계에만 씀
 */
@Getter @Setter @NoArgsConstructor
public class AdminTimetableReqDto {

    private Long schoolId;
    private Integer year;
    private String term;
    private String department;
    private String title;
    private String source;
    private List<AdminCourseReqDto> courses;
}
