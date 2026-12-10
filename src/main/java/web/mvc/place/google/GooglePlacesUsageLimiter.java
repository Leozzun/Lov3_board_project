package web.mvc.place.google;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.repository.AiDailyUsageRepository;
import web.mvc.repository.MemberDailyUsageRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/**
 * Google Places 하루 호출 제한 (AiUsageLimiter와 같은 방식, 같은 표 ai_daily_usage)
 * - 호출 전에 먼저 1회 차감 (Google이 실패해도 차감 → 보수적)
 * - 별도 트랜잭션(REQUIRES_NEW): 호출한 쪽이 롤백돼도 횟수는 남음
 * - AI 전체 한도(ai.limit.total)에는 들어가지 않음
 * - Details는 회원 1명당 하루 상한도 따로 (member_daily_usage). 개인 상한을 넘으면 전체 한도는 깎지 않음
 */
@Component
public class GooglePlacesUsageLimiter {

    private final AiDailyUsageRepository usageRepository;
    private final Clock clock;
    private final MemberDailyUsageRepository memberUsageRepository;
    private final Map<GoogleApi, Integer> limits = new EnumMap<>(GoogleApi.class);
    private final int detailsPerMember;
    private final Map<GoogleApi, Integer> perMember = new EnumMap<>(GoogleApi.class);

    public GooglePlacesUsageLimiter(AiDailyUsageRepository usageRepository, MemberDailyUsageRepository memberUsageRepository, Clock clock,
                                    @Value("${google.places.limit.text-search}") int textSearch,
                                    @Value("${google.places.limit.details}") int details,
                                    @Value("${google.places.limit.details-per-member}") int detailsPerMember,
                                    @Value("${google.places.limit.nearby:30}") int nearby,
                                    @Value("${google.places.limit.photo:30}") int photo,
                                    @Value("${google.places.limit.photo-per-member:10}") int photoPerMember,
                                    @Value("${google.places.limit.cafe-search-per-member:10}") int cafeSearchPerMember) {
        this.usageRepository = usageRepository;
        this.memberUsageRepository = memberUsageRepository;
        this.clock = clock;
        limits.put(GoogleApi.GOOGLE_TEXT_SEARCH, textSearch);
        limits.put(GoogleApi.GOOGLE_DETAILS, details);
        this.detailsPerMember = detailsPerMember;
        limits.put(GoogleApi.GOOGLE_NEARBY, nearby);
        limits.put(GoogleApi.GOOGLE_PHOTO, photo);
        perMember.put(GoogleApi.GOOGLE_DETAILS, detailsPerMember);
        perMember.put(GoogleApi.GOOGLE_PHOTO, photoPerMember);
        perMember.put(GoogleApi.GOOGLE_CAFE_SEARCH, cafeSearchPerMember);
    }

    // 회원별 하루 상한 (사진·카페 검색·Details, U5-3). 안이면 1회 차감하고 true
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryAcquireForMember(GoogleApi api, Long memberNo) {
        LocalDate today = LocalDate.now(clock);
        memberUsageRepository.ensureRow(today, memberNo, api.name());
        return memberUsageRepository.incrementIfBelow(today, memberNo, api.name(), perMember.get(api));
    }

    // 회원별 Details 하루 상한 안이면 1회 차감하고 true (전체 한도보다 먼저 확인)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryAcquireDetailsForMember(Long memberNo) {
        LocalDate today = LocalDate.now(clock);
        String feature = GoogleApi.GOOGLE_DETAILS.name();
        memberUsageRepository.ensureRow(today, memberNo, feature);
        return memberUsageRepository.incrementIfBelow(today, memberNo, feature, detailsPerMember);
    }

    // 한도 안이면 1회 차감하고 true
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryAcquire(GoogleApi api) {
        LocalDate today = LocalDate.now(clock);
        usageRepository.ensureRow(today, api.name());
        return usageRepository.incrementIfBelow(today, api.name(), limits.get(api));
    }

    @Transactional(readOnly = true)
    public int todayCount(GoogleApi api) {
        return usageRepository.countsForDate(LocalDate.now(clock)).getOrDefault(api.name(), 0);
    }

    public int limit(GoogleApi api) {
        return limits.get(api);
    }
}
