-- 가입 화면 3단계 (2026-12-09): 닉네임은 가입 화면에서 빼고 온보딩 첫 단계(PUT /members/my/name)로
-- 가입 직후 name = NULL. 유니크 키는 그대로 (MySQL 유니크 키는 NULL끼리 비교하지 않음)
ALTER TABLE `member` MODIFY `name` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL;
