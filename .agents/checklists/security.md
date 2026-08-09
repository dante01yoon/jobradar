# 보안 변경 체크리스트

인증, 사용자·관리자 API, 외부 입력, 알림 channel, 비밀값 또는 개인정보를 변경할 때 사용한다. 해당하지 않는 항목은 이유를 기록하고 제외한다.

## 인증과 session

- [ ] 비밀번호는 BCrypt cost 정책을 우회하지 않고 저장되는가?
- [ ] access token의 issuer, subject, role, expiry와 signature 검증이 유지되는가?
- [ ] refresh token rotation이 이전 token을 폐기하고 family reuse를 탐지하는가?
- [ ] logout과 reuse 탐지가 관련 refresh family를 확실히 무효화하는가?
- [ ] 계정 비활성화와 권한 변경이 기존 session에 미치는 영향이 정의됐는가?

## Cookie, Origin, CSRF와 CORS

- [ ] refresh cookie가 `Secure`, `HttpOnly`, `SameSite=Strict` 조건을 유지하는가?
- [ ] refresh·logout 요청이 허용 Origin과 CSRF token을 모두 검사하는가?
- [ ] CORS method·header·credential 설정이 실제 브라우저 요청과 맞는가?
- [ ] 허용 Origin 비교가 suffix, substring 또는 잘못된 scheme으로 우회되지 않는가?
- [ ] 오류 응답이 token, cookie 또는 내부 보안 설정을 노출하지 않는가?

## 권한과 관리자 기능

- [ ] 사용자 endpoint와 관리자 endpoint의 역할 검사가 분리되는가?
- [ ] URL 보호뿐 아니라 service 경계에서도 소유권 또는 역할을 검증하는가?
- [ ] bootstrap은 두 환경 변수가 모두 있을 때만 동작하는가?
- [ ] 기존 사용자를 덮어쓰거나 임의로 관리자로 승격하지 않는가?
- [ ] DLQ replay, source 변경과 reindex 같은 관리자 동작이 감사 가능한가?

## 암호화와 비밀값

- [ ] Discord webhook 등 복호화가 필요한 값은 AES-GCM 인증 암호화를 사용하는가?
- [ ] nonce 재사용 가능성이 없는가?
- [ ] ciphertext format과 key rotation이 기존 데이터와 호환되는가?
- [ ] JWT·AES·SMTP·webhook·비밀번호가 Git, log, metric, trace, exception 또는 response에 노출되지 않는가?
- [ ] `.env.example`에는 실제 값 없이 필요한 변수 이름만 있는가?
- [ ] 테스트는 실제 자격 증명 대신 명백한 fixture를 사용하는가?

## 외부 입력과 네트워크

- [ ] source URL이 허용 scheme, host와 redirect 정책을 통과하는가?
- [ ] 내부·loopback·link-local·metadata 주소로의 SSRF를 막는가?
- [ ] DNS resolve 이후 주소와 redirect 대상도 다시 검증하는가?
- [ ] XML external entity와 DTD를 비활성화해 XXE를 막는가?
- [ ] classpath·file resource가 허용 root 밖으로 나가는 path traversal을 막는가?
- [ ] 연결·읽기 timeout, 응답 크기와 공고 수 상한이 있는가?
- [ ] 외부 오류 본문을 그대로 사용자 응답이나 log에 복사하지 않는가?

## 개인정보와 알림

- [ ] 알림 payload에 필요한 최소 사용자 정보만 포함되는가?
- [ ] 사용자별 inbox·subscription 조회가 소유권을 검증하는가?
- [ ] 외부 전송 결과가 불명확하면 `UNKNOWN`으로 남는가?
- [ ] `UNKNOWN` delivery가 운영자 확인 없이 자동 재발송되지 않는가?
- [ ] backup과 운영 로그의 개인정보 보존·접근 경계가 유지되는가?

## 검증 증거

- [ ] 권한 없음, 만료, reuse, 잘못된 Origin과 CSRF 실패 테스트가 있는가?
- [ ] secret·개인정보 비노출 assertion이 있는가?
- [ ] SSRF·XXE·path traversal 회귀 테스트가 있는가?
- [ ] 관련 application context와 HTTP integration test를 실행했는가?
- [ ] `.agents/scripts/verify-full.sh`를 실행했는가?
- [ ] 실제 provider smoke를 실행하지 않았다면 미검증 항목으로 기록했는가?
