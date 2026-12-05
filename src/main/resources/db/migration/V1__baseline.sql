-- V1: Flyway 도입 시점(2026-12-06) 운영 DB 스키마 (mysqldump --no-data 기준)
-- 운영·로컬처럼 테이블이 이미 있는 DB에서는 baseline으로만 기록되고 실행되지 않음. 빈 DB에서만 실행됨.
-- 외래키 순서 때문에 덤프(알파벳 순)와 달리 member → place → board → date_request 순서로 생성

CREATE TABLE `member` (
  `age` int DEFAULT NULL,
  `member_no` bigint NOT NULL AUTO_INCREMENT,
  `reg_date` datetime(6) DEFAULT NULL,
  `gender` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL,
  `name` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `id` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `email` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL,
  `introduce` varchar(300) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL,
  `profile_img` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL,
  `pwd` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `role` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  PRIMARY KEY (`member_no`),
  UNIQUE KEY `UKjp8ds32yg1soswx2rkiagm768` (`id`),
  UNIQUE KEY `UKmbmcqelty0fbrvxp1q58dn57t` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `place` (
  `place_id` bigint NOT NULL AUTO_INCREMENT,
  `place_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `place_info` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL,
  `place_img` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL,
  PRIMARY KEY (`place_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `board` (
  `view_count` int NOT NULL,
  `board_id` bigint NOT NULL AUTO_INCREMENT,
  `member_no` bigint NOT NULL,
  `place_id` bigint NOT NULL,
  `reg_date` datetime(6) DEFAULT NULL,
  `update_date` datetime(6) DEFAULT NULL,
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `content` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  PRIMARY KEY (`board_id`),
  KEY `FKbuilrr84cdwl9mlya721oe7jp` (`member_no`),
  KEY `FKd1vst92ujsp42m7ocm6970qi9` (`place_id`),
  CONSTRAINT `FKbuilrr84cdwl9mlya721oe7jp` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`),
  CONSTRAINT `FKd1vst92ujsp42m7ocm6970qi9` FOREIGN KEY (`place_id`) REFERENCES `place` (`place_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `date_request` (
  `board_id` bigint NOT NULL,
  `reg_date` datetime(6) DEFAULT NULL,
  `request_id` bigint NOT NULL AUTO_INCREMENT,
  `sender_no` bigint NOT NULL,
  `update_date` datetime(6) DEFAULT NULL,
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `message` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  PRIMARY KEY (`request_id`),
  KEY `FKtioikncnvmclkowckuek6omyf` (`board_id`),
  KEY `FKbmxjrwf326b59xffush30k303` (`sender_no`),
  CONSTRAINT `FKbmxjrwf326b59xffush30k303` FOREIGN KEY (`sender_no`) REFERENCES `member` (`member_no`),
  CONSTRAINT `FKtioikncnvmclkowckuek6omyf` FOREIGN KEY (`board_id`) REFERENCES `board` (`board_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
