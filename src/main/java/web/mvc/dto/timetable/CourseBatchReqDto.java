package web.mvc.dto.timetable;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// 과목 여러 개 한 번에 저장 (U4-4 AI 미리보기, U4-6 과목 목록). 전부 저장되거나 전부 안 됨. source: MANUAL / AI_TEXT / AI_IMAGE / CATALOG(과목 목록에서 여러 개). 과목마다 적은 source는 안 봄
@Getter @Setter @NoArgsConstructor
public class CourseBatchReqDto {

    private String source;
    private List<CourseReqDto> courses;
}
