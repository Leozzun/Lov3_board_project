package web.mvc.dto.timetable;

// 과목 목록 설정 (SPEC 7-6). noticeSeen: 안내를 봤음(false면 화면이 안내 띠를 보여 줌), excluded: 내 과목을 쓰지 않기
public record CatalogSettingResDto(boolean noticeSeen, boolean excluded) {
}
