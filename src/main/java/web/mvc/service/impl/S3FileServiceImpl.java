package web.mvc.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import web.mvc.exception.FileException;
import web.mvc.service.S3FileService;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.UUID;

/**
 * S3 파일 저장
 * - 저장 위치(키): {prefix}/{dir}/{UUID}.{확장자}  예) prod/profile/3f2a...e1.jpg
 * - prefix는 dev(로컬) / prod(운영)
 * - 버킷은 비공개. 화면에서 볼 때는 getUrl()로 만든 서명 URL 사용
 */
@Service
public class S3FileServiceImpl implements S3FileService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;   // 10MB

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucket;
    private final String prefix;
    private final Duration urlExpiration;

    public S3FileServiceImpl(S3Client s3Client,
                             S3Presigner s3Presigner,
                             @Value("${aws.s3.bucket}") String bucket,
                             @Value("${aws.s3.prefix}") String prefix,
                             @Value("${aws.s3.url-expiration-minutes}") long urlExpirationMinutes) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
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

        // 확장자·Content-Type은 클라이언트가 바꿀 수 있으므로 파일 앞부분으로 실제 형식 확인
        ImageType type = detectImageType(file);

        String key = prefix + "/" + dir + "/" + UUID.randomUUID() + "." + type.extension;

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(type.contentType)
                .build();

        try (InputStream in = file.getInputStream()) {
            s3Client.putObject(request, RequestBody.fromInputStream(in, file.getSize()));
        } catch (IOException e) {
            throw new FileException("파일을 읽을 수 없습니다.");
        }

        return key;
    }

    @Override
    public String getUrl(String key) {

        if (key == null || key.isBlank()) {
            return null;
        }

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(urlExpiration)
                .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(key).build())
                .build();

        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    @Override
    public void delete(String key) {

        if (key == null || key.isBlank()) {
            return;
        }

        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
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

    // 파일 시그니처(앞 12바이트)로 형식 판별
    // JPEG: FF D8 FF / PNG: 89 50 4E 47 0D 0A 1A 0A / WEBP: "RIFF" ???? "WEBP"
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

        throw new FileException("jpg, png, webp 이미지만 올릴 수 있습니다.");
    }
}
