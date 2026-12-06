package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// 온보딩 활동 지역 입력 (1~3개)
@Getter @Setter @NoArgsConstructor
public class RegionsReqDto {

    private List<Long> regionIds;
}
