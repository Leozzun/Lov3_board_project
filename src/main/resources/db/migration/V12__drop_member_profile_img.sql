-- V12: member.profile_img 삭제 (4단계 마무리)
-- 사진은 V9부터 member_photo에 저장 (기존 profile_img 값은 V9에서 sort_order 0 대표 사진으로 옮김, 운영 행 수 일치 확인 2026-12-07)
ALTER TABLE `member` DROP COLUMN `profile_img`;
