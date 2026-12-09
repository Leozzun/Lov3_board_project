package web.mvc.dto.timetable;

import lombok.AllArgsConstructor;
import lombok.Getter;

// 글 붙여넣기 오늘 남은 횟수·글자 수 한도 (U4-4, 화면 안내용)
@Getter @AllArgsConstructor
public class ParseUsageResDto {

    private final int remainingToday;
    private final int dailyLimit;
    private final int maxChars;
}
