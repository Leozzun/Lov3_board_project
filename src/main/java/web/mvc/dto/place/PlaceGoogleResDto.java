package web.mvc.dto.place;

import lombok.Getter;

/**
 * 장소 상세의 Google 정보 (Details Essentials, 보여줄 때만 조회하고 저장하지 않음)
 * - available=false면 reason과 mapsUrl만: 화면은 저장된 이름 + 지도 링크로 대체 표시
 */
@Getter
public class PlaceGoogleResDto {

    // reason 값
    public static final String MEMBER_LIMIT = "MEMBER_LIMIT";       // 이 회원의 오늘 상한 (전체 한도는 안 깎음)
    public static final String DAILY_LIMIT = "DAILY_LIMIT";         // 서비스 전체 오늘 한도
    public static final String NOT_CONFIGURED = "NOT_CONFIGURED";   // Google 키 없음
    public static final String NOT_FOUND = "NOT_FOUND";             // Google에서 장소를 찾지 못함 (폐업·삭제)
    public static final String FAILED = "FAILED";                   // 오류·시간 초과·거부

    private final boolean available;
    private final String reason;
    private final String address;
    private final Double lat;
    private final Double lng;
    private final String mapsUrl;

    private PlaceGoogleResDto(boolean available, String reason, String address, Double lat, Double lng, String mapsUrl) {
        this.available = available;
        this.reason = reason;
        this.address = address;
        this.lat = lat;
        this.lng = lng;
        this.mapsUrl = mapsUrl;
    }

    public static PlaceGoogleResDto of(String address, Double lat, Double lng, String mapsUrl) {
        return new PlaceGoogleResDto(true, null, address, lat, lng, mapsUrl);
    }

    public static PlaceGoogleResDto unavailable(String reason, String mapsUrl) {
        return new PlaceGoogleResDto(false, reason, null, null, null, mapsUrl);
    }
}
