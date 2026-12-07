-- V15: AI 하루 호출 횟수 (6단계). 비용 방어용 하루 제한(기능별 + 전체)을 세는 표
-- 호출 전에 1을 더함 (Lambda가 실패해도 횟수는 차감 → 보수적으로 막음)
CREATE TABLE `ai_daily_usage` (
  `usage_date` date NOT NULL,
  `feature` varchar(30) NOT NULL,
  `call_count` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`usage_date`, `feature`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
