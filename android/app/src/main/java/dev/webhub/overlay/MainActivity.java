package dev.webhub.overlay;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        col.setPadding(p, p, p, p);

        TextView title = new TextView(this);
        title.setText("WebHub Overlay");
        title.setTextSize(22);
        col.addView(title);

        status = new TextView(this);
        status.setTextSize(15);
        status.setPadding(0, dp(12), 0, dp(12));
        col.addView(status);

        col.addView(button("1. Izinkan tampil di atas aplikasi lain", v ->
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())))));
        col.addView(button("2. Mulai layanan overlay", v -> {
            startForegroundService(new Intent(this, OverlayService.class));
            status.postDelayed(this::refresh, 700);
        }));
        col.addView(button("Tes: buka YouTube Music", v ->
                startForegroundService(new Intent(this, OverlayService.class)
                        .putExtra(OverlayService.EXTRA_OPEN_URL, "https://music.youtube.com"))));
        col.addView(button("Hentikan layanan", v -> {
            stopService(new Intent(this, OverlayService.class));
            status.postDelayed(this::refresh, 700);
        }));

        TextView hint = new TextView(this);
        hint.setText("\nSetelah layanan aktif, buka Minecraft (Zalith) lalu tekan tombol B untuk menu WebHub, "
                + "N untuk tampil/sembunyi overlay. Petakan tombol B dan N di editor kontrol Zalith.");
        hint.setTextSize(14);
        col.addView(hint);

        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        status.setText("Izin overlay: " + (Settings.canDrawOverlays(this) ? "OK" : "BELUM DIBERIKAN")
                + "\nLayanan: " + (OverlayService.running ? "AKTIF (port " + OverlayService.PORT + ")" : "mati"));
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
