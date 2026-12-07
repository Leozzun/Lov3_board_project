package web.mvc.dto.place;

import lombok.Getter;

// 관리자 화면: Google 키 설정 여부, 오늘 호출 수 / 하루 한도
@Getter
public class GooglePlacesStatusResDto {

    private final boolean configured;
    private final int textSearchCount;
    private final int textSearchLimit;
    private final int detailsCount;
    private final int detailsLimit;

    public GooglePlacesStatusResDto(boolean configured, int textSearchCount, int textSearchLimit, int detailsCount, int detailsLimit) {
        this.configured = configured;
        this.textSearchCount = textSearchCount;
        this.textSearchLimit = textSearchLimit;
        this.detailsCount = detailsCount;
        this.detailsLimit = detailsLimit;
    }
}
