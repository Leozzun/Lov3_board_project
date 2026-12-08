-- V22: 안 쓰는 회원 컬럼 삭제 (UNIV3 U1)
-- age: 예전 직접 입력 값 (나이는 birth_date로 계산)
-- wanted_date: 원하는 데이트 (LOV3 코스 추천용, 2026-12-09 완전 삭제 결정)
ALTER TABLE `member` DROP COLUMN `age`, DROP COLUMN `wanted_date`;
