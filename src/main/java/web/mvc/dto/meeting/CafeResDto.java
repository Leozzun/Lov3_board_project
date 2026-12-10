package web.mvc.dto.meeting;

// 카페 카드 (U5-3). 볼 때 Google에서 받은 값, 저장하지 않음. available=false면 이름·주소 없이 지도 링크만 (한도 초과·실패)
public record CafeResDto(String placeId, String name, String address, String mapsUrl, boolean available) {
}
