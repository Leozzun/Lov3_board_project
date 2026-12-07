package web.mvc.place.resolver.extract;

/** 글 → 장소 언급 목록. 구현체를 바꿔 모델·방식을 교체할 수 있어요. */
public interface PlaceExtractor {

    ExtractionResult extract(String text);
}
