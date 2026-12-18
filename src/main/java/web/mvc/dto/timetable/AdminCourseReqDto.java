package web.mvc.dto.timetable;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 등록 과목 (U4-6 5단계). originKey: 수정할 때 원래 과목의 key(등록분 응답의 key) → 숨긴 과목이면 내용이 바뀌어도 계속 숨김
@Getter @Setter @NoArgsConstructor
public class AdminCourseReqDto extends CourseReqDto {

    private String originKey;
}
