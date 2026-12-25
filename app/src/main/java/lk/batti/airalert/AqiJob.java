package lk.batti.airalert;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.net.Uri;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class AqiJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try {
                check();
            } catch (Exception e) {
                android.util.Log.w("AqiJob", e);
            }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    private void check() throws Exception {
        SharedPreferences p = getSharedPreferences("aqi", MODE_PRIVATE);
        URL url = new URL("https://air-quality-api.open-meteo.com/v1/air-quality?latitude="
                + p.getString("lat", "7.8167") + "&longitude=" + p.getString("lon", "81.5667")
                + "&current=us_aqi");
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        StringBuilder body = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) body.append(line);
        }
        int aqi = (int) Math.round(new JSONObject(body.toString()).getJSONObject("current").getDouble("us_aqi"));

        if (aqi < p.getInt("limit", 101)) {
            p.edit().putBoolean("alerted", false).apply();
            return;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (p.getBoolean("alerted", false) || !nm.areNotificationsEnabled()) return;

        NotificationChannel ch = new NotificationChannel("aqi", "Air quality alerts",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.alert),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        ch.enableVibration(true);
        nm.createNotificationChannel(ch);

        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        nm.notify(1, new Notification.Builder(this, "aqi")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("⚠ Air Quality Alert: AQI " + aqi)
                .setContentText(p.getString("name", "Mavadivembu"))
                .setSubText("MMC Technical Solutions")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
        p.edit().putBoolean("alerted", true).apply();
    }
}
