-- V2: 로컬 디스크 사진 경로(/images/파일명) → S3 키(legacy/파일명)
-- 기존 파일은 배포 전에 S3 {dev|prod}/legacy/ 로 미리 올려둠 (docs/DEPLOY_ENV.md 2-6 절차)
-- '/images/'로 시작하는 값만 바꿈. 다른 값(null, 이미 S3 키인 값)은 건드리지 않음
-- '/images/'는 8글자 → 9번째 글자부터가 파일명
-- 되돌리기 SQL은 docs/DEPLOY_ENV.md 참고

UPDATE member
SET profile_img = CONCAT('legacy/', SUBSTRING(profile_img, 9))
WHERE profile_img LIKE '/images/%';

UPDATE place
SET place_img = CONCAT('legacy/', SUBSTRING(place_img, 9))
WHERE place_img LIKE '/images/%';
