# SSAIREN | Android Test Module

응급의료 지원 플랫폼 SSAIREN의 모바일 연동을 검토하기 위한 Java 기반 Android 보조 모듈입니다. 최종 팀 앱과 구분되는 테스트 프로젝트입니다.

## 구현 구성

| 컴포넌트 | 역할 |
| --- | --- |
| [RecordingService](MockMedApp/app/src/main/java/com/example/mockmed/RecordingService.java) | Foreground Service에서 영상 녹화 및 오디오 스트리밍 제어 |
| [CameraHelper](MockMedApp/app/src/main/java/com/example/mockmed/CameraHelper.java) | CameraX 영상 녹화 |
| [AudioStreamer](MockMedApp/app/src/main/java/com/example/mockmed/AudioStreamer.java) | PCM 오디오 스트리밍 |
| [ApiClient](MockMedApp/app/src/main/java/com/example/mockmed/ApiClient.java) | OkHttp WebSocket 연결 및 JSON 메시지 처리 |

## 데이터 흐름

```mermaid
flowchart LR
    A[Android Activity] --> S[RecordingService]
    S --> C[CameraX]
    S --> D[AudioStreamer]
    C --> F[Local video file]
    D --> W[ApiClient / WebSocket]
    W --> B[Server]
```

## 개발 관점

- 영상 녹화와 오디오 스트리밍을 서비스 단위로 관리
- 종료 요청 시 오디오 스트리밍을 중단하고 flush 메시지를 보낸 뒤 영상 녹화를 종료
- 영상 녹화 완료 콜백에서 서비스 종료 처리

## 최종 프로젝트

최종 SSAIREN 팀 앱의 Kotlin 기반 분할 녹화 및 파일별 업로드 기능은 이 Java 테스트 모듈과 별도 구현입니다.

- [SSAIREN 팀 저장소](https://github.com/Pong0882/SSAIREN)
- [최종 앱 바디캠 구현 커밋](https://github.com/Pong0882/SSAIREN/commit/bb070587dc5e5ee07040aa7c37596bfa3378edf3)
- [자동 업로드 및 로그인 통합 커밋](https://github.com/Pong0882/SSAIREN/commit/00c884935578b2ee95a2551db68149403d6e33a2)

Android Studio에서 `MockMedApp`을 열 수 있습니다. 실행에는 별도의 서버 환경과 기기 권한 설정이 필요합니다. 운영 환경 실행 및 성능은 보장하지 않습니다.
