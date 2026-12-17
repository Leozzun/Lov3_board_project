package web.mvc.dto.timetable;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 내 과목을 과목 목록에 쓰지 않기
@Getter @Setter @NoArgsConstructor
public class CatalogSettingReqDto {

    private Boolean excluded;
}
