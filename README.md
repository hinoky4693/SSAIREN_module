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

## 팀 앱과의 연결

이 저장소는 Java로 만든 테스트 앱입니다. 아래 Kotlin 코드는 SSAIREN 팀 앱에서 녹화를 분할하고 남은 파일을 전송하는 과정을 보여줍니다.

| 확인할 내용 | 구현 |
| --- | --- |
| 8분 타이머와 녹화 종료 | [VideoRecordingService](https://github.com/Pong0882/SSAIREN/blob/master/FE/ssairen_app/app/src/main/java/com/example/ssairen_app/service/VideoRecordingService.kt#L378-L401) |
| 업로드 성공 시에만 로컬 파일 삭제 | [파일별 전송 처리](https://github.com/Pong0882/SSAIREN/blob/master/FE/ssairen_app/app/src/main/java/com/example/ssairen_app/service/VideoRecordingService.kt#L413-L455) |
| 저장 폴더를 탐색해 남은 영상 전송 | [ApiVideoUploader](https://github.com/Pong0882/SSAIREN/blob/master/FE/ssairen_app/app/src/main/java/com/example/ssairen_app/data/ApiVideoUploader.kt#L159-L211) |

[전송 실패 사례와 설계 기록](https://github.com/hinoky4693/hinoky4693/blob/main/docs/video-upload-retry.md) / [SSAIREN 팀 저장소](https://github.com/Pong0882/SSAIREN)

## 실행 환경

Android Studio에서 `MockMedApp`을 엽니다. 녹화와 오디오 스트리밍을 확인하려면 기기 권한과 별도 서버 설정이 필요합니다.
