package web.mvc.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import web.mvc.domain.Meeting;
import web.mvc.domain.MeetingCafe;
import web.mvc.domain.School;
import web.mvc.place.google.GoogleApi;
import web.mvc.place.google.GoogleMeetingPlacesClient;
import web.mvc.place.google.GoogleMeetingPlacesClient.LatLng;
import web.mvc.place.google.GoogleMeetingPlacesClient.PlaceHit;
import web.mvc.place.google.GoogleMeetingPlacesClient.PlaceInfo;
import web.mvc.place.google.GoogleMeetingPlacesClient.Photo;
import web.mvc.place.google.GooglePlacesUsageLimiter;
import web.mvc.repository.MeetingCafeRepository;
import web.mvc.util.CafePicker;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 미팅 카페 (U5-3, SPEC 9-7·19). Google 호출 전에 하루 한도부터 확인하고, 실패·한도 초과면 빈 값 → 화면은 대체 표시
 * - 추천: 모임 승인 때 기준 학교(학팅은 번호가 가장 작은 학교) 위치 → Nearby Search 후보 20곳 → CafePicker로 3곳. 같은 학교·같은 주 모임이 이미 받았으면 그대로 씀
 * - place_id만 저장(meeting_cafe, meeting_match.cafe_place_id). 이름·주소·사진·좌표는 저장하지 않음
 * 부르는 쪽 트랜잭션에 참여함 (저장은 Google 호출이 성공한 뒤에만)
 */
@Slf4j
@Component
public class MeetingCafeService {

    private final GoogleMeetingPlacesClient client;
    private final GooglePlacesUsageLimiter limiter;
    private final MeetingCafeRepository cafeRepository;
    private final int radiusM;
    private final int count;
    private final int searchRadiusM;
    private final int candidates;
    private final CafePicker.Criteria criteria;

    public MeetingCafeService(GoogleMeetingPlacesClient client, GooglePlacesUsageLimiter limiter, MeetingCafeRepository cafeRepository,
                              @Value("${meeting.cafe.radius-m:1000}") int radiusM,
                              @Value("${meeting.cafe.count:3}") int count,
                              @Value("${meeting.cafe.search-radius-m:2000}") int searchRadiusM,
                              @Value("${meeting.cafe.candidates:20}") int candidates,
                              @Value("${meeting.cafe.min-rating:4.0}") double minRating,
                              @Value("${meeting.cafe.min-reviews:30}") int minReviews,
                              @Value("${meeting.cafe.fallback-min-rating:3.5}") double fallbackRating,
                              @Value("${meeting.cafe.fallback-min-reviews:10}") int fallbackReviews) {
        this.client = client;
        this.limiter = limiter;
        this.cafeRepository = cafeRepository;
        this.radiusM = radiusM;
        this.count = count;
        this.searchRadiusM = searchRadiusM;
        this.candidates = candidates;
        this.criteria = new CafePicker.Criteria(count, minRating, minReviews, fallbackRating, fallbackReviews);
    }

    // 추천 카페의 기준 학교: 과팅은 그 학교, 학팅은 번호가 가장 작은 학교 (2026-12-10 기본안, 바꾸는 건 U7 후보)
    public static Optional<School> baseSchool(Meeting meeting) {
        return meeting.getSchools().stream().min(Comparator.comparing(School::getSchoolId));
    }

    public List<String> recommended(Long meetingId) {
        return cafeRepository.findByMeetingIdOrderBySortOrder(meetingId).stream().map(MeetingCafe::getGooglePlaceId).toList();
    }

    // 추천 받기 → 저장한 개수. force면 같은 주 공유를 쓰지 않고 새로 조회 (관리자 "다시 찾기")
    public int recommend(Meeting meeting, boolean force) {
        Optional<School> base = baseSchool(meeting);
        if (base.isEmpty() || base.get().getGooglePlaceId() == null) return 0;
        if (!force) {
            LocalDateTime from = meeting.getMeetAt().toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
            List<MeetingCafe> shared = cafeRepository.findSharedInWeek(meeting.getMeetingId(), base.get().getSchoolId(), from, from.plusDays(7));
            if (!shared.isEmpty()) {
                Long source = shared.get(0).getMeetingId();
                return save(meeting.getMeetingId(), shared.stream().filter(c -> c.getMeetingId().equals(source)).map(MeetingCafe::getGooglePlaceId).toList());
            }
        }
        try {
            Optional<LatLng> center = schoolLocation(base.get());
            if (center.isEmpty()) return 0;
            if (!limiter.tryAcquire(GoogleApi.GOOGLE_NEARBY)) {
                log.info("추천 카페 하루 한도 초과 meeting={}", meeting.getMeetingId());
                return 0;
            }
            // 후보 20곳 → 사진·평점·리뷰 수로 3곳 (평점·리뷰 수는 여기서만 쓰고 버림)
            List<CafePicker.Candidate> pool = client.nearbyCafes(center.get(), radiusM, candidates).stream()
                    .map(c -> new CafePicker.Candidate(c.placeId(), c.rating(), c.userRatingCount(), c.hasPhoto())).toList();
            List<String> ids = CafePicker.pick(pool, criteria);
            return save(meeting.getMeetingId(), ids);
        } catch (RuntimeException e) {
            log.warn("추천 카페 실패 meeting={} ({})", meeting.getMeetingId(), e.getClass().getSimpleName());
            return 0;
        }
    }

    private int save(Long meetingId, List<String> placeIds) {
        cafeRepository.deleteByMeeting(meetingId);
        for (int i = 0; i < placeIds.size(); i++) cafeRepository.save(new MeetingCafe(meetingId, i, placeIds.get(i)));
        return placeIds.size();
    }

    // 대표의 카페 검색 (회원 하루 10회, 전체는 Text Search 150회와 같이 셈). 한도 초과·실패는 빈 값
    public Optional<List<PlaceHit>> searchCafes(Long memberNo, Meeting meeting, String query) {
        if (!limiter.tryAcquireForMember(GoogleApi.GOOGLE_CAFE_SEARCH, memberNo)) return Optional.empty();
        try {
            LatLng center = baseSchool(meeting).flatMap(this::schoolLocation).orElse(null);
            if (!limiter.tryAcquire(GoogleApi.GOOGLE_TEXT_SEARCH)) return Optional.empty();
            return Optional.of(client.searchText(query, "cafe", center, searchRadiusM, 5));
        } catch (RuntimeException e) {
            log.warn("카페 검색 실패 ({})", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    // 관리자 학교 위치 고르기: 학교 이름으로 검색 (Text Search 하루 150회 같이 셈)
    public Optional<List<PlaceHit>> searchSchools(String query) {
        if (!limiter.tryAcquire(GoogleApi.GOOGLE_TEXT_SEARCH)) return Optional.empty();
        try {
            return Optional.of(client.searchText(query, null, null, 0, 5));
        } catch (RuntimeException e) {
            log.warn("학교 위치 검색 실패 ({})", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    // 카페 카드 (이름·주소·지도 링크): Details 회원 50 / 전체 300 같이 셈
    public Optional<PlaceInfo> info(Long memberNo, String placeId) {
        if (!limiter.tryAcquireForMember(GoogleApi.GOOGLE_DETAILS, memberNo) || !limiter.tryAcquire(GoogleApi.GOOGLE_DETAILS)) return Optional.empty();
        try {
            return client.info(placeId);
        } catch (RuntimeException e) {
            log.warn("카페 정보 실패 ({})", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    // 카페 대표 사진 (사진 1장 = 1회, 회원 10 / 전체 30)
    public Optional<Photo> photo(Long memberNo, String placeId) {
        if (!limiter.tryAcquireForMember(GoogleApi.GOOGLE_PHOTO, memberNo) || !limiter.tryAcquire(GoogleApi.GOOGLE_PHOTO)) return Optional.empty();
        try {
            return client.photo(placeId, 640);
        } catch (RuntimeException e) {
            log.warn("카페 사진 실패 ({})", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private Optional<LatLng> schoolLocation(School school) {
        if (school.getGooglePlaceId() == null || !limiter.tryAcquire(GoogleApi.GOOGLE_DETAILS)) return Optional.empty();
        return client.location(school.getGooglePlaceId());
    }
}
