package web.mvc.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.lambda.LambdaClient;

import java.time.Duration;

/**
 * AI Lambda 클라이언트 (자격 증명은 S3Config와 같은 방식: 로컬은 aws.profile, 운영은 EC2 IAM 역할)
 * - 전체 시간 제한 ai.timeout-seconds(35초, Lambda 타임아웃 30초보다 조금 길게), 연결 2초
 * - 재시도 없음: 시간 초과 후 다시 부르면 사용자가 더 오래 기다리고 비용도 두 번 나감
 */
@Configuration
public class AiConfig {

    @Value("${aws.region}")
    private String region;

    @Value("${aws.profile:}")
    private String profile;

    @Value("${ai.timeout-seconds}")
    private int timeoutSeconds;

    @Bean
    public LambdaClient lambdaClient() {
        Duration timeout = Duration.ofSeconds(timeoutSeconds);
        return LambdaClient.builder()
                .region(Region.of(region))
                .credentialsProvider(credentialsProvider())
                .httpClientBuilder(ApacheHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(2))
                        .socketTimeout(timeout))
                .overrideConfiguration(c -> c
                        .apiCallTimeout(timeout)
                        .apiCallAttemptTimeout(timeout)
                        .retryStrategy(b -> b.maxAttempts(1)))
                .build();
    }

    private AwsCredentialsProvider credentialsProvider() {
        if (profile.isBlank()) {
            return DefaultCredentialsProvider.builder().build();
        }
        return ProfileCredentialsProvider.create(profile);
    }
}
