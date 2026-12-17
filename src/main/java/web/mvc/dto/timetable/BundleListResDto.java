package web.mvc.dto.timetable;

import java.math.BigDecimal;
import java.util.List;

/**
 * 우리 과 시간표 목록 (SPEC 7-6). 회원 번호·학기 번호·시각·인원수는 넣지 않음 (필드를 바꾸면 TimetableBundleApiTest도)
 * department: 내 학과 (없으면 null이고 목록은 비어 있음 → 화면이 학과 입력을 안내)
 */
public record BundleListResDto(String department, List<Item> timetables) {

    // key: 내용으로 만든 값, official: 관리자가 등록한 학과 시간표, titles: 그 제목("1학년 A반"), mine: 지금 내 시간표와 같음
    // credits: 학점 합계. 2명 이상 같은 값이 없는 과목이 하나라도 있으면 null
    public record Item(String key, boolean official, List<String> titles, boolean mine, BigDecimal credits, List<String> courseNames) {
    }
}
