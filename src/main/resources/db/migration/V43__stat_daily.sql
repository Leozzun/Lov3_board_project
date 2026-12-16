-- V43: 관리자 지표용 날짜별 집계 (UNIV3 U8)
-- stat_daily: 매일 04:10 StatSnapshotService가 건수만 저장 (회원 번호·글 내용 없음 → 보관 기간 정리 대상 아님)
--   원본(미팅 기록 1년, 지운 글·댓글 30일, 처리한 신고 1년)이 지워져도 지난 숫자가 남게 하려는 표
--   metric: StatMetric 이름. 미팅 지표(MEET_*)는 stat_date = 그 주 월요일, 나머지는 그날
--   school_id: 0 = 전체 합계, 그 밖은 학교 번호 (0을 쓰려고 FK 없음)
-- 인덱스 5개: 날짜 범위로 세는 쿼리용
CREATE TABLE `stat_daily` (
  `stat_date` date NOT NULL,
  `metric` varchar(40) NOT NULL,
  `school_id` bigint NOT NULL DEFAULT 0,
  `value` int NOT NULL,
  PRIMARY KEY (`stat_date`, `metric`, `school_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

ALTER TABLE `member`
  ADD KEY `idx_member_reg_date` (`reg_date`),
  ADD KEY `idx_member_withdraw_date` (`withdraw_date`);
ALTER TABLE `board` ADD KEY `idx_board_reg_date` (`reg_date`);
ALTER TABLE `board_comment` ADD KEY `idx_board_comment_reg_date` (`reg_date`);
ALTER TABLE `report` ADD KEY `idx_report_reg_date` (`reg_date`);
