package web.mvc.dto.timetable;

import java.math.BigDecimal;

// 과목 목록·자동완성에 들어가는 과목 한 줄 (서버 안에서만, 응답에 넣지 않음). memberNo가 null이면 관리자 등록분
public record CatalogCourseRow(String key, Long courseId, Long semesterId, Long memberNo, String name, String professor, String room, BigDecimal credit) {
}
