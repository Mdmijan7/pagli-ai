package com.tenaction.pagliai.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.tenaction.pagliai.R;
import com.tenaction.pagliai.agent.AgentPerformanceMetrics;
import com.tenaction.pagliai.service.PagliFloatingBubbleService;

public class MainActivity extends AppCompatActivity {

    private TextView tvMetricsStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvMetricsStatus = findViewById(R.id.tvMetricsStatus);
        Button btnStartBubble = findViewById(R.id.btnStartBubble);
        Button btnEnableAccessibility = findViewById(R.id.btnEnableAccessibility);
        Button btnEnableNotification = findViewById(R.id.btnEnableNotification);

        requestAudioPermission();

        btnStartBubble.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
                Toast.makeText(this, "বস, ফ্লোটিং বাবুল চালানোর জন্য Overlay পারমিশন দিন", Toast.LENGTH_LONG).show();
            } else {
                Intent serviceIntent = new Intent(this, PagliFloatingBubbleService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent);
                } else {
                    startService(serviceIntent);
                }
                Toast.makeText(this, "পাগলি এআই ফ্লোটিং বাবুল চালু হয়েছে!", Toast.LENGTH_SHORT).show();
            }
        });

        btnEnableAccessibility.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            Toast.makeText(this, "লিস্ট থেকে 'পাগলি এআই (Pagli AI)' অন করুন", Toast.LENGTH_LONG).show();
        });

        btnEnableNotification.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            Toast.makeText(this, "অমনিচ্যানেল মেসেজ এজেন্টের জন্য পারমিশন দিন", Toast.LENGTH_LONG).show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        tvMetricsStatus.setText("বস, এজেন্ট রিপোর্ট: " + AgentPerformanceMetrics.getInstance().getStatusSummary());
    }

    private void requestAudioPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, 200);
        }
    }
}
