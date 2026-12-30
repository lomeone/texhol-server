# CONTEXT.md

**프로젝트**: texhol-server
**목적**: TEXHOL(홀덤펍 예약·게임 운영 관리) 백엔드

## 현재 상태

- 매장, 플레이어, 게임 타입, 게임 세션, 예약, 게임 엔트리(바이인·리바이·싯아웃)의 도메인 서비스가 있다.
- v2 전환 중(`docs/v2/PLAN.md`). S4(로그인·권한·계정, 게임, 예약·참가·리바이, 정정·결제 현황)까지 GraphQL에 있고, 기존 연산은 제거했다.
- 2026-12-30: `lomeone-server`를 복사해 texhol과 무관한 코드·문서를 제거하고 새 git 이력으로 시작했다. 원격은 `lomeone/texhol-server`(공개)다.

## TODO

- v2 S5~S6 (`docs/v2/PLAN.md`)
- 도메인 제약(유니크 키 등)에 대한 persistence 통합 테스트
- CI와 배포 파이프라인. 배포 전에 `gradle.properties`의 `imageRegistry/serviceName` ECR 저장소가 필요하다.
