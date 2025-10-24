package com.example.mockmed;

import android.util.Log;

import com.example.mockmed.models.QuestionnaireDraft;
import com.google.gson.Gson;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/** WebSocket 클라이언트: JSON 송신/수신 및 상세 로그 */
public class ApiClient {
    private static final String TAG = "ApiClient";

    private final String baseUrl;
    private final String wsUrl;
    private final OkHttpClient client;
    private final Gson gson = new Gson();
    private WebSocket webSocket;

    public interface QuestionnaireListener { void onDraft(QuestionnaireDraft draft); }

    public ApiClient(String baseUrl, String wsUrl) {
        this.baseUrl = baseUrl;
        this.wsUrl = wsUrl;
        this.client = new OkHttpClient.Builder()
                .readTimeout(0, TimeUnit.MILLISECONDS) // WS는 무한 대기
                .build();
    }

    public void connectWebSocket(final QuestionnaireListener listener) {
        Log.d(TAG, "Connecting WS: " + wsUrl); // ★ 어떤 URL로 붙는지 로그
        Request req = new Request.Builder().url(wsUrl).build();
        webSocket = client.newWebSocket(req, new WebSocketListener() {
            @Override public void onOpen(WebSocket ws, Response res) {
                Log.d(TAG, "WS opened, code=" + (res != null ? res.code() : "null"));
                // 핑 메시지 전송(서버 콘솔에서 확인 가능)
                try { ws.send("{\"type\":\"ping\",\"from\":\"client\"}"); } catch (Exception ignored) {}
            }

            @Override public void onMessage(WebSocket ws, String text) {
                Log.d(TAG, "WS recv: " + text);
                try {
                    QuestionnaireDraft dq = gson.fromJson(text, QuestionnaireDraft.class);
                    if (dq != null && listener != null) listener.onDraft(dq);
                } catch (Exception e) {
                    Log.w(TAG, "WS parse (non-draft) message: " + text);
                }
            }

            @Override public void onFailure(WebSocket ws, Throwable t, Response r) {
                Log.e(TAG, "WS failed: " + t + " resp=" + (r != null ? r.code() : "null"));
            }

            @Override public void onClosed(WebSocket ws, int code, String reason) {
                Log.d(TAG, "WS closed: " + code + " / " + reason);
            }
        });
    }

    public void sendJson(String json) {
        if (webSocket == null) {
            Log.e(TAG, "sendJson but webSocket is null. not connected.");
            return;
        }
        boolean ok = webSocket.send(json);
        if (!ok) Log.e(TAG, "sendJson failed (ok=false): " + json);
    }

    public void close() {
        try {
            if (webSocket != null) webSocket.close(1000, null);
        } catch (Exception ignored) {}
        webSocket = null;
    }
}
