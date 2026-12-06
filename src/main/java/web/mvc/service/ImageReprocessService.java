package web.mvc.service;

import web.mvc.dto.admin.ImageReprocessResDto;

public interface ImageReprocessService {

    // DB가 참조하는 사진(회원 사진, 장소 사진)을 리사이즈·메타데이터 제거해서 같은 키에 덮어씀
    // 이미 처리된 객체는 건너뜀 (여러 번 실행해도 화질이 계속 떨어지지 않음). dryRun이면 대상만 알려주고 바꾸지 않음
    ImageReprocessResDto reprocess(boolean dryRun);
}
