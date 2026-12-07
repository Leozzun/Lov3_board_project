-- V17: 회원별 하루 호출 횟수 (7-4). 전체 한도(ai_daily_usage)와 별개로 한 사람이 다 쓰지 못하게
-- feature: GOOGLE_DETAILS (장소 상세 Google 정보). 이후 회원별 제한이 필요한 기능도 같은 표 사용
-- 호출 전에 1을 더함. 회원이 지워지면 같이 삭제
CREATE TABLE `member_daily_usage` (
  `usage_date` date NOT NULL,
  `member_no` bigint NOT NULL,
  `feature` varchar(30) NOT NULL,
  `call_count` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`usage_date`, `member_no`, `feature`),
  KEY `idx_member_daily_usage_member` (`member_no`),
  CONSTRAINT `fk_member_daily_usage_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
