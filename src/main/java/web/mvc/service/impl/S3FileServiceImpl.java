package web.mvc.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import web.mvc.exception.FileException;
import web.mvc.image.ImageProcessor;
import web.mvc.service.S3FileService;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * S3 파일 저장
 * - 업로드: tmp/{회원번호}/{UUID}.jpg (임시) → 저장할 때 profile/·place/{UUID}.jpg로 복사
 * - DB에 저장하는 키: {dir}/{UUID}.jpg  예) profile/3f2a...e1.jpg  (기존 사진은 legacy/원래파일명)
 * - 실제 S3 위치: {prefix}/{키}  예) prod/profile/3f2a...e1.jpg
 * - prefix는 dev(로컬) / prod(운영). DB 값에 넣지 않아서 같은 DB 값이 어느 환경에서나 통함
 * - 버킷은 비공개. 화면에서 볼 때는 getUrl()로 만든 서명 URL 사용
 */
@Slf4j
@Service
public class S3FileServiceImpl implements S3FileService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;   // 10MB

    // 처리(리사이즈·메타데이터 제거)를 마친 객체 표시. 기존 사진 재처리 때 이미 처리한 객체는 건너뜀
    public static final String PROCESSED_METADATA_KEY = "lov3-processed";

    // upload()가 만드는 키의 파일명 부분: UUID.확장자
    private static final Pattern UPLOADED_FILE_NAME =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)");

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final ImageProcessor imageProcessor;
    private final String bucket;
    private final String prefix;
    private final Duration urlExpiration;

    public S3FileServiceImpl(S3Client s3Client,
                             S3Presigner s3Presigner,
                             ImageProcessor imageProcessor,
                             @Value("${aws.s3.bucket}") String bucket,
                             @Value("${aws.s3.prefix}") String prefix,
                             @Value("${aws.s3.url-expiration-minutes}") long urlExpirationMinutes) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.imageProcessor = imageProcessor;
        this.bucket = bucket;
        this.prefix = prefix;
        this.urlExpiration = Duration.ofMinutes(urlExpirationMinutes);
    }

    @Override
    public String upload(MultipartFile file, String dir) {

        if (file == null || file.isEmpty()) {
            throw new FileException("파일이 없습니다.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new FileException("파일은 10MB 이하만 올릴 수 있습니다.");
        }

        // 확장자·Content-Type은 클라이언트가 바꿀 수 있으므로 파일 앞부분으로 실제 형식 확인 (허용 형식만 통과)
        detectImageType(file);

        // 리사이즈·회전 반영·메타데이터 제거 후 항상 JPEG로 저장
        byte[] processed;
        try {
            processed = imageProcessor.toJpeg(file.getBytes());
        } catch (IOException e) {
            throw new FileException("파일을 읽을 수 없습니다.");
        }

        String key = dir + "/" + UUID.randomUUID() + ".jpg";

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(s3Key(key))
                .contentType("image/jpeg")
                .metadata(Map.of(PROCESSED_METADATA_KEY, "1"))
                .build();
        s3Client.putObject(request, RequestBody.fromBytes(processed));

        return key;
    }

    @Override
    public String getUrl(String key) {
        return getUrl(key, urlExpiration);
    }

    @Override
    public String getUrl(String key, Duration expiration) {

        if (key == null || key.isBlank()) {
            return null;
        }

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(expiration)
                .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(s3Key(key)).build())
                .build();

        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    @Override
    public void delete(String key) {

        if (key == null || key.isBlank()) {
            return;
        }

        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(s3Key(key)).build());
    }

    @Override
    public String tempDir(Long ownerNo) {
        return "tmp/" + ownerNo;
    }

    @Override
    public boolean isOwnTempKey(String key, Long ownerNo) {
        String expectedStart = tempDir(ownerNo) + "/";
        return key != null
                && key.startsWith(expectedStart)
                && UPLOADED_FILE_NAME.matcher(key.substring(expectedStart.length())).matches();
    }

    @Override
    public String copyToFinal(String tempKey, String dir) {
        String finalKey = dir + "/" + UUID.randomUUID() + ".jpg";
        try {
            // 메타데이터(lov3-processed)는 그대로 복사됨
            s3Client.copyObject(CopyObjectRequest.builder()
                    .sourceBucket(bucket).sourceKey(s3Key(tempKey))
                    .destinationBucket(bucket).destinationKey(s3Key(finalKey))
                    .build());
        } catch (S3Exception e) {
            // 없는 키(만료·삭제)는 ListBucket 권한이 없어서 404 대신 403으로 옴
            log.warn("임시 사진 복사 실패: {} ({})", tempKey, e.statusCode());
            throw new FileException("업로드한 사진을 찾을 수 없어요. 사진을 다시 올려주세요.");
        }
        deleteOnRollback(finalKey);
        return finalKey;
    }

    // 트랜잭션이 롤백되면 삭제 (커밋되면 그대로 둠)
    private void deleteOnRollback(String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    deleteQuietly(key);
                }
            }
        });
    }

    @Override
    public boolean isProcessed(String key) {
        return "1".equals(s3Client.headObject(HeadObjectRequest.builder().bucket(bucket).key(s3Key(key)).build())
                .metadata().get(PROCESSED_METADATA_KEY));
    }

    @Override
    public byte[] download(String key) {
        return s3Client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(s3Key(key)).build()).asByteArray();
    }

    @Override
    public void overwriteProcessed(String key, byte[] jpeg) {
        s3Client.putObject(PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(s3Key(key))
                        .contentType("image/jpeg")
                        .metadata(Map.of(PROCESSED_METADATA_KEY, "1"))
                        .build(),
                RequestBody.fromBytes(jpeg));
    }

    @Override
    public void deleteAfterCommit(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteQuietly(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(key);
            }
        });
    }

    private void deleteQuietly(String key) {
        try {
            delete(key);
        } catch (Exception e) {
            log.warn("S3 사진 삭제 실패 (DB 변경은 완료됨): {}", key, e);
        }
    }

    // DB 키 → 실제 S3 위치
    private String s3Key(String key) {
        return prefix + "/" + key;
    }

    // 허용하는 이미지 형식
    private enum ImageType {
        JPEG("jpg", "image/jpeg"),
        PNG("png", "image/png"),
        WEBP("webp", "image/webp");

        private final String extension;
        private final String contentType;

        ImageType(String extension, String contentType) {
            this.extension = extension;
            this.contentType = contentType;
        }
    }

    // HEIC/HEIF(아이폰 기본 사진 형식)의 ftyp 브랜드
    private static final java.util.Set<String> HEIC_BRANDS =
            java.util.Set.of("heic", "heix", "hevc", "hevx", "heim", "heis", "hevm", "hevs", "mif1", "msf1");

    // 파일 시그니처(앞 12바이트)로 형식 판별
    // JPEG: FF D8 FF / PNG: 89 50 4E 47 0D 0A 1A 0A / WEBP: "RIFF" ???? "WEBP"
    // HEIC: ???? "ftyp" + 브랜드(heic 등) → 지원하지 않는다고 따로 안내
    private ImageType detectImageType(MultipartFile file) {

        byte[] header;
        try (InputStream in = file.getInputStream()) {
            header = in.readNBytes(12);
        } catch (IOException e) {
            throw new FileException("파일을 읽을 수 없습니다.");
        }

        if (header.length >= 3
                && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            return ImageType.JPEG;
        }
        if (header.length >= 8
                && Arrays.equals(Arrays.copyOf(header, 8),
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A})) {
            return ImageType.PNG;
        }
        if (header.length >= 12
                && new String(header, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
                && new String(header, 8, 4, StandardCharsets.US_ASCII).equals("WEBP")) {
            return ImageType.WEBP;
        }

        if (header.length >= 12
                && new String(header, 4, 4, StandardCharsets.US_ASCII).equals("ftyp")
                && HEIC_BRANDS.contains(new String(header, 8, 4, StandardCharsets.US_ASCII))) {
            throw new FileException("HEIC는 지원하지 않아요. JPG, PNG, WEBP로 올려주세요.");
        }

        throw new FileException("jpg, png, webp 이미지만 올릴 수 있습니다.");
    }
}
