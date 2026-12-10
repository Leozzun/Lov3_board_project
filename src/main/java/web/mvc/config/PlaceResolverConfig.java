package web.mvc.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import web.mvc.place.google.GoogleApi;
import web.mvc.place.google.GoogleMeetingPlacesClient;
import web.mvc.place.google.GooglePlaceDetailsClient;
import web.mvc.place.google.GooglePlacesUsageLimiter;
import web.mvc.place.resolver.core.ClusterAdjuster;
import web.mvc.place.resolver.core.Scorer;
import web.mvc.place.resolver.core.ScoringConfig;
import web.mvc.place.resolver.search.GooglePlaceSearchClient;
import web.mvc.place.resolver.search.PlaceSearchClient;
import web.mvc.place.resolver.search.SearchQuota;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 장소 확정 (place-resolver-lab의 LabConfig에서 가져옴, 7단계)
 * - 점수·신뢰도·거리 보정 값은 place-resolver.* (lab과 같은 값)
 * - Google 검색·상세: 연결 2초, 응답 5초, 재시도 없음. 키는 google.places.api-key (환경변수 GOOGLE_PLACES_API_KEY, 저장소에 없음)
 * - 하루 한도: google.places.limit.* (GooglePlacesUsageLimiter)
 */
@Configuration
public class PlaceResolverConfig {

    @Bean
    public ScoringConfig scoringConfig(@Value("${place-resolver.w-name}") double wName,
                                       @Value("${place-resolver.w-region}") double wRegion,
                                       @Value("${place-resolver.w-category}") double wCategory,
                                       @Value("${place-resolver.high-threshold}") double highThreshold,
                                       @Value("${place-resolver.high-margin}") double highMargin,
                                       @Value("${place-resolver.medium-threshold}") double mediumThreshold,
                                       @Value("${place-resolver.cluster-free-km}") double clusterFreeKm,
                                       @Value("${place-resolver.cluster-max-km}") double clusterMaxKm,
                                       @Value("${place-resolver.cluster-max-penalty}") double clusterMaxPenalty) {
        return new ScoringConfig(wName, wRegion, wCategory, highThreshold, highMargin, mediumThreshold,
                clusterFreeKm, clusterMaxKm, clusterMaxPenalty);
    }

    @Bean
    public Scorer scorer(ScoringConfig cfg) {
        return new Scorer(cfg);
    }

    @Bean
    public ClusterAdjuster clusterAdjuster(ScoringConfig cfg) {
        return new ClusterAdjuster(cfg);
    }

    // 장소마다 검색어 변형을 동시에 보내는 스레드 (최대 8곳 × 2개)
    @Bean(destroyMethod = "shutdown")
    public ExecutorService placeSearchExecutor(@Value("${place-resolver.threads}") int threads) {
        return Executors.newFixedThreadPool(threads);
    }

    @Bean
    public PlaceSearchClient placeSearchClient(@Value("${google.places.api-key:}") String apiKey,
                                               @Value("${google.places.page-size}") int pageSize) {
        return new GooglePlaceSearchClient(googleRestClient(), apiKey, pageSize);
    }

    @Bean
    public GooglePlaceDetailsClient googlePlaceDetailsClient(@Value("${google.places.api-key:}") String apiKey) {
        return new GooglePlaceDetailsClient(googleRestClient(), apiKey);
    }

    // 미팅 카페·학교 위치 (U5-3)
    @Bean
    public GoogleMeetingPlacesClient googleMeetingPlacesClient(@Value("${google.places.api-key:}") String apiKey) {
        return new GoogleMeetingPlacesClient(googleRestClient(), apiKey);
    }

    // 장소 추출 검색: 검색어 1개마다 Google Text Search 하루 한도에서 1회 차감
    @Bean
    public SearchQuota textSearchQuota(GooglePlacesUsageLimiter usageLimiter) {
        return () -> usageLimiter.tryAcquire(GoogleApi.GOOGLE_TEXT_SEARCH);
    }

    private static RestClient googleRestClient() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().requestFactory(factory).build();
    }
}
