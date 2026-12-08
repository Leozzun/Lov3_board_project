-- V21: 게시판 초기화 + 장소 연결 끊기 (UNIV3 U1)
-- 운영 글은 모두 테스트용이라 전부 삭제 (2026-12-09 결정, 배포 전 백업에 board 포함)
-- place_id는 NULL 허용으로 바꾸고 새 글은 장소 없이 저장. U3에서 게시판 종류·학교 컬럼을 넣을 때 place_id는 삭제
DELETE FROM `board`;
ALTER TABLE `board` MODIFY `place_id` bigint NULL;
