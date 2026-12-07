package web.mvc.service;

import web.mvc.dto.ai.AiStatusResDto;

public interface AiAdminService {

    // Lambda 연결 확인 (Bedrock은 호출하지 않음, 하루 제한에 세지 않음) + 오늘 호출 수
    AiStatusResDto ping();
}
