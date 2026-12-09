# lov3_ai Lambda

함수 하나 + `task`로 구분 (`ping`, `place_extract`, `timetable_parse`(`mode: text` U4-4, `mode: image` U4-5 — 같은 모델 환경변수), 이후 `safety_check`, `selfie_screen`, `group_intro`).
콘솔 생성·권한·환경변수는 `docs/AWS_AI_SETUP.md`.

테스트 (Bedrock은 가짜, AWS 호출 없음, boto3 필요):
```
cd lambda/lov3_ai && python3 -m unittest -v
```
배포: Lambda 콘솔 코드 탭에 `lambda_function.py`만 붙여넣고 Deploy (dev·prod 둘 다). 새 task는 모델 환경변수(`MODEL_<TASK>`)도 추가해야 함 (없으면 `MODEL_NOT_CONFIGURED`)
