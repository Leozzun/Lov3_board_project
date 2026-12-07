package web.mvc.place.resolver.core;

public enum Confidence {
    /** 미리 선택해두고 사용자는 확인만 */
    HIGH,
    /** 후보 몇 개를 보여주고 고르게 함 */
    MEDIUM,
    /** 못 찾았을 가능성이 큼: 직접 검색 유도 */
    LOW,
    /** 검색 결과 자체가 없음 */
    NOT_FOUND
}
