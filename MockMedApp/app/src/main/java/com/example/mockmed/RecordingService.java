package com.example.mockmed;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import org.json.JSONObject;

import java.io.File;
import java.util.UUID;

/**
 * 포그라운드 서비스:
 * - CameraX 녹화(오디오 포함: CameraHelper.withAudioEnabled() 필요)
 * - AudioStreamer(PCM → WS) 병행
 * - Stop: 오디오 stop → 서버에 pcm_flush → 비디오 stop (Finalize 콜백에서 종료)
 */
public class RecordingService extends Service {
    private static final String TAG = "RecordingService";

    // USB(ADB reverse): 127.0.0.1, Wi-Fi: PC IP
    private static final String BASE_URL = "http://127.0.0.1:8080";
    private static final String WS_URL   = "ws://127.0.0.1:8080/ws";

    public static final String ACTION_START = "com.example.mockmed.action.START";
    public static final String ACTION_STOP  = "com.example.mockmed.action.STOP";

    private ApiClient api;
    private CameraHelper camera;
    private AudioStreamer audio;

    private boolean isRecording = false;
    private final String sessionId = UUID.randomUUID().toString();

    @Override public void onCreate() {
        super.onCreate();

        // 알림 채널 + 포그라운드 진입
        createChannel();
        Notification noti = buildNoti("촬영/음성 전송 중", "세션: " + sessionId, true);
        Log.d(TAG, "startForeground now");
        startForeground(1001, noti);

        // 네트워크/카메라 준비
        api = new ApiClient(BASE_URL, WS_URL);
        camera = new CameraHelper(this);

        // Finalize 콜백: 파일 저장 완료 후 안전 종료
        camera.setCallbacks(new CameraHelper.VideoCallbacks() {
            @Override public void onStart() { /* no-op */ }
            @Override public void onStatus(long durationNs) { /* no-op */ }

            @Override public void onFinalize(Uri savedUri, Integer errorCode) {
                Log.d(TAG, "onFinalize uri=" + savedUri + " err=" + errorCode);
                isRecording = false;
                stopForeground(true);
                stopSelf();
            }
        });

        // 서버로부터 문진표 초안이 오면 로그
        api.connectWebSocket(draft -> Log.d(TAG, "Questionnaire: " + draft));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = (intent != null && intent.getAction() != null) ? intent.getAction() : ACTION_START;
        Log.d(TAG, "onStartCommand action=" + action);

        if (ACTION_START.equals(action)) {
            if (!isRecording) {
                // 저장 폴더 준비 (Movies/videos)
                File out = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "videos");
                if (!out.exists()) out.mkdirs();

                // 비디오+오디오 녹화 시작
                camera.startVideo(out);

                // ★ AudioStreamer는 Context를 넘겨서 생성 (권한 체크용)
                audio = new AudioStreamer(this, api, sessionId);
                audio.start();

                isRecording = true;
                updateOngoingNoti("촬영/음성 전송 중", "세션: " + sessionId);
            }
            return START_STICKY;

        } else if (ACTION_STOP.equals(action)) {
            Log.d(TAG, "ACTION_STOP received");

            // 1) 오디오 중지
            try { if (audio != null) audio.stop(); } catch (Exception ignore) {}

            // 1-1) 서버에 PCM flush 요청 (서버가 WAV로 저장)
            try {
                JSONObject flush = new JSONObject();
                flush.put("type", "pcm_flush");
                flush.put("sessionId", sessionId);
                flush.put("sr", 16000);
                api.sendJson(flush.toString());
            } catch (Exception ignore) {}

            // 2) 비디오 정지 (Finalize 콜백에서 서비스 종료)
            camera.stopVideo();

            // 3) 알림 문구 업데이트(선택)
            updateOngoingNoti("저장 마무리 중…", "잠시만 기다려주세요");

            return START_NOT_STICKY;
        }

        return START_STICKY;
    }

    @Override public void onDestroy() {
        super.onDestroy();
        // 가드: 혹시 남아있다면 정리
        try { camera.stopVideo(); } catch (Exception ignore) {}
        try { if (audio != null) audio.stop(); } catch (Exception ignore) {}
        try { api.close(); } catch (Exception ignore) {}
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    // ----- 알림 유틸 -----

    private void createChannel() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel("rec", "Recording", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Video/Audio foreground recording");
        nm.createNotificationChannel(ch);
    }

    private Notification buildNoti(String title, String text, boolean ongoing) {
        return new NotificationCompat.Builder(this, "rec")
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setOngoing(ongoing)
                .build();
    }

    private void updateOngoingNoti(String title, String text) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.notify(1001, buildNoti(title, text, true));
    }
}
