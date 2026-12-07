package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Place;
import web.mvc.domain.Region;
import web.mvc.dto.place.ExtractedPlaceResDto;
import web.mvc.dto.place.GoogleCandidateResDto;
import web.mvc.dto.place.GooglePlacesStatusResDto;
import web.mvc.dto.place.PlaceConfirmReqDto;
import web.mvc.dto.place.PlaceConfirmResDto;
import web.mvc.dto.place.PlaceExtractResDto;
import web.mvc.exception.PlaceException;
import web.mvc.place.google.GoogleApi;
import web.mvc.place.google.GoogleMapsLinks;
import web.mvc.place.google.GooglePlacesUsageLimiter;
import web.mvc.place.resolver.core.PlaceCandidate;
import web.mvc.place.resolver.core.ScoredCandidate;
import web.mvc.place.resolver.extract.ExtractionException;
import web.mvc.place.resolver.resolve.PlaceResolver;
import web.mvc.place.resolver.resolve.ResolveResult;
import web.mvc.place.resolver.resolve.ResolvedMention;
import web.mvc.place.resolver.search.PlaceSearchClient;
import web.mvc.place.resolver.search.SearchAuthException;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.repository.RegionRepository;
import web.mvc.service.AdminPlaceService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 관리자 장소 추출·확정 (7단계)
 * - 추출: 트랜잭션 없이 (AI·Google을 기다리는 동안 DB 연결을 잡지 않음). 저장은 확정 때만
 * - Google 키가 없으면 AI를 부르기 전에 거절 (AI 하루 한도를 아낌)
 * - AI를 못 쓰면 AiUnavailableException이 그대로 → 503/429 "지금은 AI 기능을 사용할 수 없어요" (화면은 직접 검색으로)
 * - 저장하는 것: google_place_id, 관리자가 확인한 이름·지역·카테고리, 등록한 관리자. Google 이름·주소·좌표는 저장하지 않음
 */
@Service
@RequiredArgsConstructor
public class AdminPlaceServiceImpl implements AdminPlaceService {

    static final int MAX_TEXT_LENGTH = 6000;
    static final int MAX_QUERY_LENGTH = 100;
    private static final Pattern GOOGLE_PLACE_ID = Pattern.compile("^[A-Za-z0-9_-]{1,300}$");
    private static final String LODGING_CODE = "AD5";   // GooglePlaceSearchClient의 숙박 코드

    private final PlaceResolver placeResolver;
    private final PlaceSearchClient searchClient;
    private final GooglePlacesUsageLimiter googleLimiter;
    private final PlaceRepository placeRepository;
    private final RegionRepository regionRepository;
    private final MemberRepository memberRepository;

    @Value("${place-resolver.top-n}")
    private int topN;

    @Override
    public PlaceExtractResDto extract(String text) {
        if (text == null || text.isBlank()) {
            throw new PlaceException("장소를 뽑을 글을 입력해 주세요.");
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            throw new PlaceException("글은 " + MAX_TEXT_LENGTH + "자까지 넣을 수 있어요.");
        }
        requireGoogleConfigured();

        long started = System.currentTimeMillis();
        ResolveResult result;
        try {
            result = placeResolver.resolve(text, topN);
        } catch (ExtractionException e) {
            throw new PlaceException("AI 응답을 읽지 못했어요. 다시 시도해 주세요.", HttpStatus.BAD_GATEWAY);
        } catch (SearchAuthException e) {
            throw new PlaceException(e.getMessage(), HttpStatus.SERVICE_UNAVAILABLE);
        }

        List<PlaceCandidate> all = result.items().stream()
                .flatMap(item -> item.candidates().stream().map(ScoredCandidate::candidate)).toList();
        Lookup lookup = lookup(all);
        List<ExtractedPlaceResDto> items = new ArrayList<>();
        for (ResolvedMention item : result.items()) {
            List<GoogleCandidateResDto> candidates = item.candidates().stream()
                    .map(sc -> toDto(sc.candidate(), sc.total(), item.mention().category(), lookup))
                    .toList();
            items.add(new ExtractedPlaceResDto(item.mention().name(), item.mention().region(), item.mention().category(),
                    item.mention().evidence(), item.confidence().name(), item.searchLimited(), candidates));
        }
        return new PlaceExtractResDto(result.overallRegion(), items, System.currentTimeMillis() - started);
    }

    @Override
    public List<GoogleCandidateResDto> searchGoogle(String query) {
        if (query == null || query.isBlank()) {
            throw new PlaceException("검색어를 입력해 주세요.");
        }
        if (query.strip().length() > MAX_QUERY_LENGTH) {
            throw new PlaceException("검색어는 " + MAX_QUERY_LENGTH + "자까지 넣을 수 있어요.");
        }
        requireGoogleConfigured();
        if (!googleLimiter.tryAcquire(GoogleApi.GOOGLE_TEXT_SEARCH)) {
            throw new PlaceException("오늘 Google 장소 검색 한도를 다 썼어요. 내일 다시 시도해 주세요.", HttpStatus.TOO_MANY_REQUESTS);
        }
        List<PlaceCandidate> found;
        try {
            found = searchClient.search(query.strip());
        } catch (SearchAuthException e) {
            throw new PlaceException(e.getMessage(), HttpStatus.SERVICE_UNAVAILABLE);
        } catch (RuntimeException e) {
            throw new PlaceException("Google 장소 검색에 실패했어요. 잠시 후 다시 시도해 주세요.", HttpStatus.BAD_GATEWAY);
        }
        Lookup lookup = lookup(found);
        return found.stream().map(c -> toDto(c, null, null, lookup)).toList();
    }

    @Override
    @Transactional
    public List<PlaceConfirmResDto> confirm(Long adminNo, PlaceConfirmReqDto dto) {
        if (dto == null || dto.getPlaces() == null || dto.getPlaces().isEmpty()) {
            throw new PlaceException("확정할 장소를 골라 주세요.");
        }
        Map<Long, Region> regions = regionRepository.findAll().stream()
                .collect(Collectors.toMap(Region::getRegionId, Function.identity()));

        // 먼저 전부 검사 (하나라도 잘못되면 아무것도 저장하지 않음)
        Set<String> seen = new HashSet<>();
        for (PlaceConfirmReqDto.Item item : dto.getPlaces()) {
            validate(item, regions);
            if (!seen.add(item.getGooglePlaceId())) {
                throw new PlaceException("같은 장소를 두 번 골랐어요.");
            }
        }

        List<PlaceConfirmResDto> results = new ArrayList<>();
        for (PlaceConfirmReqDto.Item item : dto.getPlaces()) {
            Place existing = placeRepository.findByGooglePlaceId(item.getGooglePlaceId()).orElse(null);
            if (existing != null) {
                // 이미 있는 place_id는 재사용 (이름·지역은 바꾸지 않음. 수정은 장소 수정 화면에서)
                results.add(new PlaceConfirmResDto(existing.getPlaceId(), existing.getPlaceName(), existing.getGooglePlaceId(), false));
                continue;
            }
            Place place = new Place();
            place.setGooglePlaceId(item.getGooglePlaceId());
            place.setPlaceName(item.getPlaceName().strip());
            place.setRegion(regions.get(item.getRegionId()));
            place.setPlaceCategory(item.getPlaceCategory());
            place.setPlaceInfo(item.getPlaceInfo() == null || item.getPlaceInfo().isBlank() ? null : item.getPlaceInfo().strip());
            place.setMember(memberRepository.getReferenceById(adminNo));
            Place saved = placeRepository.save(place);
            results.add(new PlaceConfirmResDto(saved.getPlaceId(), saved.getPlaceName(), saved.getGooglePlaceId(), true));
        }
        return results;
    }

    @Override
    public GooglePlacesStatusResDto googleStatus() {
        return new GooglePlacesStatusResDto(searchClient.isConfigured(),
                googleLimiter.todayCount(GoogleApi.GOOGLE_TEXT_SEARCH), googleLimiter.limit(GoogleApi.GOOGLE_TEXT_SEARCH),
                googleLimiter.todayCount(GoogleApi.GOOGLE_DETAILS), googleLimiter.limit(GoogleApi.GOOGLE_DETAILS));
    }

    private void requireGoogleConfigured() {
        if (!searchClient.isConfigured()) {
            throw new PlaceException("Google 장소 검색이 설정되지 않아 지금은 사용할 수 없어요.", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private void validate(PlaceConfirmReqDto.Item item, Map<Long, Region> regions) {
        if (!Boolean.TRUE.equals(item.getPublicConfirmed())) {
            throw new PlaceException("공개 장소인지 확인해 주세요. (숙박업소·개인 공간은 등록할 수 없어요)");
        }
        if (item.getGooglePlaceId() == null || !GOOGLE_PLACE_ID.matcher(item.getGooglePlaceId()).matches()) {
            throw new PlaceException("Google 장소 ID가 올바르지 않아요.");
        }
        String name = item.getPlaceName() == null ? "" : item.getPlaceName().strip();
        if (name.isEmpty() || name.length() > 100) {
            throw new PlaceException("장소 이름은 1~100자로 입력해 주세요.");
        }
        if (item.getRegionId() == null || !regions.containsKey(item.getRegionId())) {
            throw new PlaceException("지역을 골라 주세요.");
        }
        if (item.getPlaceCategory() == null || !Place.CATEGORIES.contains(item.getPlaceCategory())) {
            throw new PlaceException("카테고리를 골라 주세요.");
        }
        if (item.getPlaceInfo() != null && item.getPlaceInfo().strip().length() > 500) {
            throw new PlaceException("설명은 500자까지 쓸 수 있어요.");
        }
    }

    // 후보 → 화면 DTO (이미 등록된 장소, 주소로 찾은 지역, 카테고리 추천)
    private GoogleCandidateResDto toDto(PlaceCandidate c, Double score, String categoryHint, Lookup lookup) {
        Place registered = lookup.registered().get(c.id());
        return new GoogleCandidateResDto(c.id(), c.name(), c.address(), LODGING_CODE.equals(c.categoryGroupCode()), score,
                GoogleMapsLinks.place(c.name(), c.id()), registered == null ? null : registered.getPlaceId(),
                suggestRegion(c.address(), lookup.regions()), suggestCategory(categoryHint, c.categoryGroupCode()));
    }

    private record Lookup(Map<String, Place> registered, List<Region> regions) {
    }

    private Lookup lookup(List<PlaceCandidate> candidates) {
        Set<String> ids = candidates.stream().map(PlaceCandidate::id).collect(Collectors.toSet());
        Map<String, Place> registered = new LinkedHashMap<>();
        if (!ids.isEmpty()) {
            placeRepository.findByGooglePlaceIdIn(ids).forEach(p -> registered.put(p.getGooglePlaceId(), p));
        }
        return new Lookup(registered, regionRepository.findAllByOrderBySortOrderAsc());
    }

    /**
     * 주소 "대한민국 서울특별시 성동구 …"로 지역 추천
     * 1) 시/도와 시/군/구가 모두 있는 지역 (수도권)  2) 없으면 시/도 단위 지역 ("부산광역시 해운대구" → 부산, 예전 이름 "전라북도"도)
     * 둘 다 없으면 null
     */
    static Long suggestRegion(String address, List<Region> regions) {
        if (address == null || address.isBlank()) {
            return null;
        }
        Set<String> words = new HashSet<>(Arrays.asList(address.split("\\s+")));
        for (Region r : regions) {
            if (!r.isWholeSido() && words.contains(r.getSido()) && words.contains(r.getSigungu())) {
                return r.getRegionId();
            }
        }
        for (Region r : regions) {
            if (r.isWholeSido() && (words.contains(r.getSido())
                    || Region.SIDO_OLD_NAMES.getOrDefault(r.getSido(), List.of()).stream().anyMatch(words::contains))) {
                return r.getRegionId();
            }
        }
        return null;
    }

    /** AI 카테고리 힌트("술집", "카페"…)를 먼저 보고, 없으면 Google 유형 코드로 */
    static String suggestCategory(String hint, String code) {
        if (hint != null && !hint.isBlank()) {
            String h = hint.strip();
            if (containsAny(h, "술집", "펍", "와인", "맥주", "칵테일", "포차", "이자카야")) return "BAR";
            if (containsAny(h, "카페", "커피", "디저트", "베이커리", "빵")) return "CAFE";
            if (containsAny(h, "식당", "맛집", "음식", "레스토랑", "브런치")) return "FOOD";
            if (containsAny(h, "전시", "미술관", "박물관", "갤러리", "공연", "영화")) return "CULTURE";
            if (containsAny(h, "관광", "공원", "산책", "전망", "명소", "시장", "거리")) return "ATTRACTION";
        }
        if (code == null) {
            return "ETC";
        }
        return switch (code) {
            case "CE7" -> "CAFE";
            case "FD6" -> "FOOD";
            case "CT1" -> "CULTURE";
            case "AT4" -> "ATTRACTION";
            default -> "ETC";
        };
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String k : keywords) {
            if (text.contains(k)) {
                return true;
            }
        }
        return false;
    }
}
