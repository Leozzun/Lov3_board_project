-- V16: AI로 확정한 Google 장소 (7단계)
-- google_place_id: Google place_id만 영구 저장 (이름·주소·좌표·사진은 저장하지 않음, 보여줄 때 조회). 기존 수동 장소는 NULL
-- place_name은 NOT NULL 유지: Google 장소도 관리자가 확인한 이름을 저장 (Google 데이터 아님)
-- region_id: 장소 탭 지역 필터, place_category: CAFE/FOOD/BAR/CULTURE/ATTRACTION/ETC, member_no: 등록한 관리자
-- 기존 장소는 새 컬럼이 모두 NULL
ALTER TABLE `place`
  ADD COLUMN `google_place_id` varchar(300) NULL,
  ADD COLUMN `region_id` bigint NULL,
  ADD COLUMN `place_category` varchar(20) NULL,
  ADD COLUMN `member_no` bigint NULL,
  ADD COLUMN `reg_date` datetime(6) NULL,
  ADD UNIQUE KEY `uk_place_google_place_id` (`google_place_id`),
  ADD KEY `idx_place_region` (`region_id`),
  ADD CONSTRAINT `fk_place_region` FOREIGN KEY (`region_id`) REFERENCES `region` (`region_id`),
  ADD CONSTRAINT `fk_place_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE SET NULL;
