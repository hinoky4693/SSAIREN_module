package com.example.mockmed;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import androidx.camera.core.CameraSelector;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.util.concurrent.ExecutionException;


public class CameraHelper {

    public interface VideoCallbacks {
        void onStart();
        void onStatus(long durationNs);
        void onFinalize(Uri savedUri, Integer errorCode);
    }
    private VideoCallbacks callbacks;  // ✅ 추가
    public void setCallbacks(VideoCallbacks cb) { this.callbacks = cb; }  // ✅ 추가


    private final Context context;
    private Recording recording;
    private ProcessCameraProvider cameraProvider;              // ✅ 추가
    private VideoCapture<Recorder> video;                      // ✅ 추가

    public CameraHelper(Context ctx) { this.context = ctx; }

    public Uri startVideo(File outputDir) {
        try {
            ListenableFuture<ProcessCameraProvider> providerFuture =
                    ProcessCameraProvider.getInstance(context);
            cameraProvider = providerFuture.get();             // ✅ 저장

            Recorder recorder = new Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HD))
                    .build();

            video = VideoCapture.withOutput(recorder);         // ✅ 저장

            cameraProvider.unbindAll();
            cameraProvider.bindToLifecycle(new FakeLifecycleOwner(),
                    CameraSelector.DEFAULT_BACK_CAMERA, video);

            File file = new File(outputDir, "rec-" + System.currentTimeMillis() + ".mp4");
            FileOutputOptions fo = new FileOutputOptions.Builder(file).build();

            recording = video.getOutput()
                    .prepareRecording(context, fo)
                    .withAudioEnabled()
                    .start(ContextCompat.getMainExecutor(context), event -> {
                        if (event instanceof VideoRecordEvent.Start) {
                            Log.d("CameraHelper", "Recording START");
                            if (callbacks != null) callbacks.onStart();
                        } else if (event instanceof VideoRecordEvent.Status) {
                            long durNs = ((VideoRecordEvent.Status) event)
                                    .getRecordingStats().getRecordedDurationNanos();
                            if (callbacks != null) callbacks.onStatus(durNs);
                        } else if (event instanceof VideoRecordEvent.Finalize) {
                            VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) event;
                            Uri out = finalizeEvent.getOutputResults().getOutputUri();
                            Integer err = (finalizeEvent.getError() == VideoRecordEvent.Finalize.ERROR_NONE)
                                    ? null
                                    : finalizeEvent.getError();
                            Log.d("CameraHelper", "FINALIZE saved=" + out + " err=" + err);
                            // ✅ 여기서 카메라 해제
                            if (cameraProvider != null) {
                                try { cameraProvider.unbindAll(); } catch (Exception ignore) {}
                            }
                            recording = null;
                            video = null;
                            if (callbacks != null) callbacks.onFinalize(out, err);
                        }
                    });
            return Uri.fromFile(file);

        } catch (ExecutionException | InterruptedException e) {
            Log.e("CameraHelper", "bind/start error", e);
            return null;
        }
    }

    public void stopVideo() {
        // ✅ Finalize 받을 때까지는 unbindAll 하지 않음
        if (recording != null) {
            recording.stop();   // Finalize 트리거
            // recording = null;  // Finalize에서 null 처리
        }
    }
}
