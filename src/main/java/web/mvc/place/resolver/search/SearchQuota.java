package web.mvc.place.resolver.search;

/** 검색 1회 허용 여부 (LOV3: Google Text Search 하루 한도. 검색어 1개 = 1회, 호출 전에 차감) */
@FunctionalInterface
public interface SearchQuota {

    boolean tryAcquire();

    SearchQuota UNLIMITED = () -> true;
}
