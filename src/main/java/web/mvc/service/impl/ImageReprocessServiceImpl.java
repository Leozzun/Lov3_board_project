package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import web.mvc.domain.MemberPhoto;
import web.mvc.domain.Place;
import web.mvc.dto.admin.ImageReprocessResDto;
import web.mvc.image.ImageProcessor;
import web.mvc.repository.MemberPhotoRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.service.ImageReprocessService;
import web.mvc.service.S3FileService;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;

/**
 * 기존 사진 재처리 (4-4 배포 후 1회 실행)
 * 4-4 이전에 올라간 사진(legacy/, profile/, place/)에는 EXIF·GPS가 남아 있을 수 있어 같은 처리를 거쳐 덮어씀
 * - DB 쓰기 없음 (키는 그대로) → 트랜잭션 없이 한 장씩 처리, 한 장이 실패해도 나머지는 계속
 * - 사진 처리는 ImageProcessor의 동시 처리 제한(2장)을 그대로 따름
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageReprocessServiceImpl implements ImageReprocessService {

    private final MemberPhotoRepository memberPhotoRepository;
    private final PlaceRepository placeRepository;
    private final S3FileService s3FileService;
    private final ImageProcessor imageProcessor;

    @Override
    public ImageReprocessResDto reprocess(boolean dryRun) {
        TreeSet<String> keys = new TreeSet<>();
        memberPhotoRepository.findAll().stream().map(MemberPhoto::getImageKey).forEach(keys::add);
        placeRepository.findAll().stream().map(Place::getPlaceImg).filter(Objects::nonNull).filter(k -> !k.isBlank()).forEach(keys::add);

        List<String> processed = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        List<ImageReprocessResDto.Failure> failed = new ArrayList<>();

        for (String key : keys) {
            try {
                if (s3FileService.isProcessed(key)) {
                    skipped.add(key);
                    continue;
                }
                if (!dryRun) {
                    s3FileService.overwriteProcessed(key, imageProcessor.toJpeg(s3FileService.download(key)));
                }
                processed.add(key);
            } catch (Exception e) {
                log.warn("사진 재처리 실패: {}", key, e);
                failed.add(new ImageReprocessResDto.Failure(key, e.getClass().getSimpleName() + ": " + e.getMessage()));
            }
        }

        log.info("사진 재처리 {}: 전체 {}, 처리 {}, 건너뜀 {}, 실패 {}",
                dryRun ? "(dryRun)" : "", keys.size(), processed.size(), skipped.size(), failed.size());
        return new ImageReprocessResDto(dryRun, keys.size(), processed, skipped, failed);
    }
}
