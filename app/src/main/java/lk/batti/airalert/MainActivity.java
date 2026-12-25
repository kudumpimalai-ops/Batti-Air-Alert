package lk.batti.airalert;

import android.Manifest;
import android.app.Activity;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        try {
            JobScheduler js = getSystemService(JobScheduler.class);
            if (js.getPendingJob(1) == null) {
                js.schedule(new JobInfo.Builder(1, new ComponentName(this, AqiJob.class))
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPeriodic(15 * 60 * 1000)
                        .setPersisted(true)
                        .build());
            }
        } catch (Exception e) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Background alerts could not start")
                    .setMessage(e.toString())
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.evaluateJavascript("stopAlarm()", null);
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        web.evaluateJavascript("if(window.load)load()", null);
    }

    private class Bridge {
        @JavascriptInterface
        public void save(String name, double lat, double lon, int limit) {
            android.content.SharedPreferences p = getSharedPreferences("aqi", MODE_PRIVATE);
            boolean changed = !name.equals(p.getString("name", "")) || limit != p.getInt("limit", 101);
            android.content.SharedPreferences.Editor e = p.edit()
                    .putString("name", name)
                    .putString("lat", String.valueOf(lat))
                    .putString("lon", String.valueOf(lon))
                    .putInt("limit", limit);
            if (changed) e.putBoolean("alerted", false);
            e.apply();
        }
    }
}
