package web.mvc.dto.meeting;

import java.util.List;

// 카페 대표 사진 (U5-3, SPEC 19). photoUri는 잠깐 쓰는 Google 주소, 저장하지 않음. 작성자 표시 필수
public record CafePhotoResDto(String photoUri, List<Author> authors) {

    public record Author(String name, String uri) {
    }
}
