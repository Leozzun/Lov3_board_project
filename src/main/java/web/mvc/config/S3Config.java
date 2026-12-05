package web.mvc.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * S3 클라이언트 설정
 * - 로컬(dev): aws.profile에 적힌 ~/.aws 프로필의 키 사용
 * - 운영(prod): aws.profile 없음 → 기본 순서로 자격 증명을 찾음 → EC2 IAM 역할 사용 (키를 서버에 두지 않음)
 */
@Configuration
public class S3Config {

    @Value("${aws.region}")
    private String region;

    @Value("${aws.profile:}")
    private String profile;

    // 업로드, 삭제용
    @Bean
    public S3Client s3Client() {
        return S3Client.builder()
                .region(Region.of(region))
                .credentialsProvider(credentialsProvider())
                .build();
    }

    // 조회용 서명 URL 생성 (AWS 호출 없이 로컬에서 서명만 함)
    @Bean
    public S3Presigner s3Presigner() {
        return S3Presigner.builder()
                .region(Region.of(region))
                .credentialsProvider(credentialsProvider())
                .build();
    }

    private AwsCredentialsProvider credentialsProvider() {
        if (profile.isBlank()) {
            return DefaultCredentialsProvider.builder().build();
        }
        return ProfileCredentialsProvider.create(profile);
    }
}
