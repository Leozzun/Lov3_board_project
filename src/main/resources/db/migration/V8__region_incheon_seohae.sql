-- V8: 인천 서구 → 서해구 (2026-07-01 행정체제 개편: 아라뱃길 남쪽 서해구, 북쪽 검단구)
-- V7은 이미 적용된 DB가 있어 수정하지 않고 이름만 변경. region_id는 그대로라 서구를 고른 회원은 자동으로 서해구

UPDATE `region` SET `sigungu` = '서해구' WHERE `sido` = '인천광역시' AND `sigungu` = '서구';
