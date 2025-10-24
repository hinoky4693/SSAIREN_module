package com.example.mockmed;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;

public class MainActivity extends ComponentActivity {
    private final String[] perms = new String[] {
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
    };
    private ActivityResultLauncher<String[]> launcher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        TextView tv = new TextView(this);
        tv.setText("MockMedApp\n영상+오디오 파이프 테스트");
        Button start = new Button(this); start.setText("Start");
        Button stop  = new Button(this); stop.setText("Stop");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(tv); root.addView(start); root.addView(stop);
        setContentView(root);

        launcher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> startIfGranted()
        );

        start.setOnClickListener(v -> ensurePermsAndStart());
        stop.setOnClickListener(v -> {
            Intent i = new Intent(this, RecordingService.class);
            i.setAction(RecordingService.ACTION_STOP);   // ✅ STOP 액션으로 보냄
            startService(i);
        });

    }

    private void ensurePermsAndStart() {
        ArrayList<String> needList = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            needList.add(Manifest.permission.CAMERA);
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            needList.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            needList.add(Manifest.permission.POST_NOTIFICATIONS);

        if (!needList.isEmpty()) {
            launcher.launch(needList.toArray(new String[0]));
        } else {
            startIfGranted();
        }
    }


    private void startIfGranted() {
        // ...
        Intent i = new Intent(this, RecordingService.class);
        i.setAction(RecordingService.ACTION_START);  // ✅ START 액션으로 보냄
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
    }
}
