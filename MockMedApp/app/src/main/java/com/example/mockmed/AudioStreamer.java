package com.example.mockmed;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.util.Base64;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.example.mockmed.models.TranscriptChunk;
import com.google.gson.Gson;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;

/**
 * 마이크 → PCM16 mono를 캡처해
 * - 200ms 분량으로 누적하여 Base64 JSON으로 WS 전송(트래픽/부하 완화)
 * - (옵션) 모의 텍스트 전송으로 파이프 상태 확인
 *
 * 실제 STT 붙일 땐 이 전송부를 STT SDK/엔드포인트 호출로 교체하면 됨.
 */
public class AudioStreamer {
    private static final String TAG = "AudioStreamer";

    private final Context appContext;     // 권한 체크용
    private final ApiClient api;
    private final String sessionId;
    private final Gson gson = new Gson();

    // 오디오 캡처 파라미터
    private static final int SAMPLE_RATE = 16000;                   // 16kHz
    private static final int CHANNEL     = AudioFormat.CHANNEL_IN_MONO;
    private static final int ENCODING    = AudioFormat.ENCODING_PCM_16BIT;

    // 전송 간격(배치): 200ms마다 한 번 전송 (필요시 100~250ms로 조절)
    private static final long SEND_INTERVAL_NS = 200_000_000L;

    // 모의 텍스트 전송 간격(프레임 카운트 기반; 순전히 데모용)
    private static final long MOCK_TXT_EVERY = 20L;

    private AudioRecord record;
    private volatile boolean running = false;

    public AudioStreamer(Context context, ApiClient api, String sessionId) {
        this.appContext = context.getApplicationContext();
        this.api = api;
        this.sessionId = sessionId;
    }

    /**
     * 마이크 캡처 시작.
     * - RECORD_AUDIO 권한이 없으면 시작하지 않음.
     * - 200ms 단위로 누적/전송.
     */
    @SuppressLint("MissingPermission") // 아래에서 직접 권한 체크 수행
    public void start() {
        // 1) 권한 가드
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "RECORD_AUDIO permission NOT granted. Audio capture will NOT start.");
            return;
        }

        // 2) 버퍼 크기 계산
        int minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING);
        final int bufferSize = (minBuf > 0) ? minBuf : SAMPLE_RATE; // 안전 가드

        // 3) AudioRecord 생성/시작
        record = new AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,      // 필요에 따라 CAMCORDER/VOICE_RECOGNITION로 변경 가능
                SAMPLE_RATE,
                CHANNEL,
                ENCODING,
                bufferSize
        );
        try {
            record.startRecording();
        } catch (IllegalStateException e) {
            Log.e(TAG, "startRecording failed", e);
            try { record.release(); } catch (Exception ignore) {}
            record = null;
            return;
        }

        running = true;

        // 4) 백그라운드 수집/전송 쓰레드
        new Thread(() -> {
            byte[] buf = new byte[bufferSize];
            long seq = 0L;

            // ★ 200ms 누적 버퍼
            ByteArrayOutputStream acc = new ByteArrayOutputStream(8 * 1024);
            long lastSendNs = System.nanoTime();

            while (running && record != null &&
                    record.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {

                int n = record.read(buf, 0, buf.length);
                if (n > 0) {
                    // (옵션) 모의 텍스트로 파이프 상태 확인
                    if (seq % MOCK_TXT_EVERY == 0L) {
                        try {
                            TranscriptChunk t = new TranscriptChunk(
                                    sessionId, seq, "(mock) patient says ... #" + seq, false);
                            api.sendJson(gson.toJson(t));
                        } catch (Exception ignore) {}
                    }

                    // ★ 누적 (200ms마다 보낼 예정)
                    acc.write(buf, 0, n);

                    long now = System.nanoTime();
                    if (now - lastSendNs >= SEND_INTERVAL_NS) {
                        // ★ 200ms 치를 한 번에 전송
                        try {
                            byte[] chunk = acc.toByteArray();
                            String b64 = Base64.encodeToString(chunk, Base64.NO_WRAP);

                            JSONObject pcm = new JSONObject();
                            pcm.put("type", "pcm");
                            pcm.put("sessionId", sessionId);
                            pcm.put("seq", seq);           // 전송 시점 기준 시퀀스 (디버깅 용)
                            pcm.put("sr", SAMPLE_RATE);
                            pcm.put("format", "pcm16_mono");
                            pcm.put("data", b64);

                            api.sendJson(pcm.toString());
                        } catch (Exception e) {
                            Log.w(TAG, "PCM batch send failed", e);
                        } finally {
                            acc.reset();                   // ★ 누적 버퍼 비우기
                            lastSendNs = now;
                        }
                    }

                    // (선택) 로컬 디버그
                    if (seq % 50L == 0L) {
                        Log.d(TAG, "read=" + n + " bytes (seq=" + seq + ")");
                    }

                    seq++;
                }
            }

            // ★ 루프 종료 시 남은 데이터가 있으면 마지막으로 한 번 더 전송
            if (acc.size() > 0) {
                try {
                    String b64 = Base64.encodeToString(acc.toByteArray(), Base64.NO_WRAP);
                    JSONObject pcm = new JSONObject();
                    pcm.put("type", "pcm");
                    pcm.put("sessionId", sessionId);
                    pcm.put("seq", seq);
                    pcm.put("sr", SAMPLE_RATE);
                    pcm.put("format", "pcm16_mono");
                    pcm.put("data", b64);
                    api.sendJson(pcm.toString());
                } catch (Exception ignore) {}
            }
        }, "AudioStreamer").start();
    }

    /** 마이크 캡처 정지 및 리소스 해제 */
    public void stop() {
        running = false;
        if (record != null) {
            try { record.stop(); } catch (Exception ignore) {}
            try { record.release(); } catch (Exception ignore) {}
            record = null;
        }
    }
}
