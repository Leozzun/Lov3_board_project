-- V27: 수도권(서울·경기·인천) 대학 초기 데이터 (UNIV3 U2, 2026-12-09)
-- 본교가 수도권인 4년제·교육대학·전문대 (사이버·방송통신·폴리텍·사관학교·대학원대학·분교 제외). 캠퍼스가 여러 곳이면 본교 지역으로 한 학교
-- 학생 메일 도메인은 학교 공식 안내로 확인한 것만 넣고 active=1, 확인 못 한 학교는 이름·지역만 active=0 (출처: docs/SCHOOL_DOMAINS.md)
-- 이미 있는 학교(신구대·서울대·고려대)는 건너뜀 (id 그대로). 인천 지역은 2026-07 행정구역 개편 이름(V8·V18 region 기준)

INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '가톨릭대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '부천시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '가톨릭대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '감리교신학대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '서대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '감리교신학대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '건국대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '광진구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '건국대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '경희대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '동대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '경희대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '광운대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '노원구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '광운대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '국민대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '성북구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '국민대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '강서대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '강서구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '강서대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '덕성여자대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '도봉구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '덕성여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '동국대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '중구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '동국대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '동덕여자대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '성북구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '동덕여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '명지대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '서대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '명지대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '삼육대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '노원구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '삼육대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '상명대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '종로구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '상명대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서강대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '마포구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서강대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서경대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '성북구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서경대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울한영대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '구로구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울한영대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울여자대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '노원구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울과학기술대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '노원구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울과학기술대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울기독대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '은평구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울기독대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울시립대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '동대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울시립대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '성공회대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '구로구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '성공회대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '성균관대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '종로구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '성균관대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '성신여자대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '성북구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '성신여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '세종대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '광진구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '세종대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '숙명여자대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '용산구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '숙명여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '숭실대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '동작구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '숭실대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '연세대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '서대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '연세대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '이화여자대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '서대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '이화여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '장로회신학대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '광진구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '장로회신학대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '중앙대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '동작구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '중앙대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '총신대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '동작구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '총신대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '추계예술대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '서대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '추계예술대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한국성서대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '노원구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한국성서대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한국외국어대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '동대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한국외국어대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한성대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '성북구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한성대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한양대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '성동구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한양대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '홍익대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '마포구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '홍익대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한국체육대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '송파구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한국체육대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울교육대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '서초구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울교육대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한국예술종합학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '성북구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한국예술종합학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '동양미래대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '구로구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '동양미래대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '명지전문대학', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '서대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '명지전문대학');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '배화여자대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '종로구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '배화여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '삼육보건대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '동대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '삼육보건대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울여자간호대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '서대문구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울여자간호대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서일대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '중랑구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서일대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '숭의여자대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '중구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '숭의여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '인덕대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '노원구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '인덕대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한양여자대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '서울특별시' AND `sigungu` = '성동구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한양여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '가천대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '성남시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '가천대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '강남대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '용인시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '강남대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '경기대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '수원시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '경기대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '단국대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '용인시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '단국대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울신학대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '부천시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울신학대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울장신대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '광주시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울장신대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '성결대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안양시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '성결대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '아주대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '수원시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '아주대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '안양대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안양시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '안양대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '용인대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '용인시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '용인대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '을지대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '성남시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '을지대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '중앙승가대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '김포시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '중앙승가대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '차의과학대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '포천시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '차의과학대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '칼빈대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '용인시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '칼빈대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '평택대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '평택시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '평택대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한경국립대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안성시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한경국립대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한국공학대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '시흥시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한국공학대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한국항공대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '고양시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한국항공대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한세대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '군포시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한세대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한신대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '오산시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한신대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '협성대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '화성시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '협성대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '화성의과학대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '화성시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '화성의과학대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '수원대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '화성시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '수원대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '신한대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '의정부시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '신한대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '대진대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '포천시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '대진대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '루터대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '용인시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '루터대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '수원가톨릭대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '화성시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '수원가톨릭대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '아신대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '양평군' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '아신대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '경기과학기술대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '시흥시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '경기과학기술대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '경민대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '의정부시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '경민대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '경복대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '남양주시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '경복대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '계원예술대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '의왕시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '계원예술대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '국제대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '평택시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '국제대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '김포대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '김포시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '김포대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '농협대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '고양시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '농협대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '대림대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안양시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '대림대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '동남보건대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '수원시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '동남보건대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '동서울대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '성남시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '동서울대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '동아방송예술대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안성시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '동아방송예술대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '동원대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '광주시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '동원대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '두원공과대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안성시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '두원공과대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '부천대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '부천시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '부천대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울예술대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안산시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서울예술대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서정대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '양주시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '서정대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '수원과학대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '화성시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '수원과학대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '수원여자대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '수원시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '수원여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '신안산대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안산시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '신안산대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '안산대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안산시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '안산대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '연성대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '안양시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '연성대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '여주대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '여주시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '여주대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '오산대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '오산시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '오산대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '용인예술과학대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '용인시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '용인예술과학대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '웅지세무대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '파주시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '웅지세무대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '유한대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '부천시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '유한대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '장안대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '화성시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '장안대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '청강문화산업대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '이천시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '청강문화산업대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '한국관광대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '경기도' AND `sigungu` = '이천시' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '한국관광대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '경인교육대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '인천광역시' AND `sigungu` = '계양구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '경인교육대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '인천대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '인천광역시' AND `sigungu` = '연수구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '인천대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '인하대학교', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '인천광역시' AND `sigungu` = '미추홀구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '인하대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '인천가톨릭대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '인천광역시' AND `sigungu` = '연수구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '인천가톨릭대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '경인여자대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '인천광역시' AND `sigungu` = '계양구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '경인여자대학교');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '인하공업전문대학', region_id, 1, NOW(6) FROM `region`
WHERE `sido` = '인천광역시' AND `sigungu` = '미추홀구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '인하공업전문대학');
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '재능대학교', region_id, 0, NOW(6) FROM `region`
WHERE `sido` = '인천광역시' AND `sigungu` = '제물포구' AND NOT EXISTS (SELECT 1 FROM `school` WHERE `school_name` = '재능대학교');

INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'yonsei.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '연세대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'g.skku.edu', 0, NOW(6) FROM `school` WHERE `school_name` = '성균관대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'ewhain.net', 0, NOW(6) FROM `school` WHERE `school_name` = '이화여자대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'konkuk.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '건국대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'dgu.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '동국대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'dongguk.edu', 0, NOW(6) FROM `school` WHERE `school_name` = '동국대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'soongsil.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '숭실대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'kookmin.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '국민대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'g.hongik.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '홍익대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'mail.hongik.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '홍익대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'uos.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '서울시립대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'hufs.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '한국외국어대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'sju.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '세종대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'kw.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '광운대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'sookmyung.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '숙명여자대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'sm.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '숙명여자대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'inha.edu', 0, NOW(6) FROM `school` WHERE `school_name` = '인하대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'ajou.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '아주대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'gachon.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '가천대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'inu.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '인천대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'dankook.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '단국대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'seoultech.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '서울과학기술대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'sungshin.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '성신여자대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'student.sungshin.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '성신여자대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'sogang.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '서강대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'sangmyung.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '상명대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'sangmyung.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '상명대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'catholic.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '가톨릭대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'hansung.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '한성대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'mju.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '명지대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'tukorea.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '한국공학대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'syuin.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '삼육대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'st.snue.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '서울교육대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'yiu.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '용인대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'hs.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '한신대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'skuniv.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '서경대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'm365.knsu.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '한국체육대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'karts.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '한국예술종합학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'office.skhu.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '성공회대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'dongyang.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '동양미래대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT `school_id`, 'itc.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '인하공업전문대학';
