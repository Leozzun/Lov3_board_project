package web.mvc.dto.timetable;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 시간표 글 붙여넣기 (U4-4). 10~3000자, AI 호출에만 쓰고 저장·로그 안 함
@Getter @Setter @NoArgsConstructor
public class ParseTextReqDto {

    private String text;
}
