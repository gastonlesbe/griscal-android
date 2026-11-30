package app.griscal.notif;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;

import android.util.Log;

import com.google.android.play.core.review.ReviewInfo;
import com.google.android.play.core.review.ReviewManager;
import com.google.android.play.core.review.ReviewManagerFactory;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;

public class WebAppActivity extends AppCompatActivity {

    public static final String EXTRA_ID_TOKEN = "id_token";
    private static final String BASE_URL = "https://griscal.app";

    private WebView webView;
    private ProgressBar progressBar;

    private static final String REVIEW_PREFS = "griscal_review";
    private static final int REVIEW_MIN_LAUNCHES = 3;
    private boolean reviewCheckedThisSession = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        requestNotificationPermission();
        requestExactAlarmPermission();
        requestBatteryOptimizationExemption();

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        // Draw edge-to-edge ourselves and handle the resulting insets below — on
        // targetSdk 35+ the system enforces this regardless, so fitsSystemWindows alone
        // is no longer enough to keep the WebView (and the forms rendered inside it,
        // e.g. editing a pet/medication/appointment) clear of the status bar, nav bar
        // and on-screen keyboard.
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        setContentView(R.layout.activity_webview);

        progressBar = findViewById(R.id.progressBar);
        webView     = findViewById(R.id.webView);

        View root = findViewById(R.id.webAppRoot);
        EdgeToEdgeUtils.applyInsets(root, true, true);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        // Without these, WebView ignores the page's responsive <meta viewport> tag and
        // renders it as a fixed-width desktop page, then scales it down to fit — so forms
        // appear squeezed/misfit instead of laying out at the device's real CSS width.
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                // Ask for a Play rating once the user is actually inside the app (not on an
                // auth/login page), after a few real sessions. We launched with 0 reviews.
                maybeAskForReview(url);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                progressBar.setVisibility(newProgress < 100 ? ProgressBar.VISIBLE : ProgressBar.GONE);
            }
        });

        // Get fresh ID token → exchange for custom token → load /mobile-auth
        // The web page signs into Firebase client-side + creates session cookie
        String passedToken = getIntent().getStringExtra(EXTRA_ID_TOKEN);
        if (passedToken != null && !passedToken.isEmpty()) {
            fetchCustomTokenAndLoad(passedToken);
        } else {
            user.getIdToken(true).addOnSuccessListener(result -> {
                fetchCustomTokenAndLoad(result.getToken());
            }).addOnFailureListener(e -> webView.loadUrl(BASE_URL + "/login"));
        }
    }

    /**
     * Google Play In-App Review. Triggered once the user is really inside the app (a griscal.app
     * page that is not the login/auth page) and only after a few sessions — never on first run and
     * never more than once. Play itself also rate-limits how often the sheet actually appears.
     */
    private void maybeAskForReview(String url) {
        if (reviewCheckedThisSession || url == null) return;
        if (!url.contains("griscal.app")) return;
        if (url.contains("/login") || url.contains("/mobile-auth")) return;
        reviewCheckedThisSession = true;

        SharedPreferences prefs = getSharedPreferences(REVIEW_PREFS, MODE_PRIVATE);
        if (prefs.getBoolean("asked", false)) return;
        int launches = prefs.getInt("launches", 0) + 1;
        prefs.edit().putInt("launches", launches).apply();
        if (launches < REVIEW_MIN_LAUNCHES) return;

        try {
            final ReviewManager manager = ReviewManagerFactory.create(this);
            manager.requestReviewFlow().addOnCompleteListener(task -> {
                if (!task.isSuccessful()) return;
                ReviewInfo info = task.getResult();
                manager.launchReviewFlow(this, info).addOnCompleteListener(r ->
                        getSharedPreferences(REVIEW_PREFS, MODE_PRIVATE)
                                .edit().putBoolean("asked", true).apply());
            });
        } catch (Exception e) {
            Log.w("GriscalReview", "in-app review unavailable: " + e.getMessage());
        }
    }

    /**
     * Exchange Firebase ID token for a custom token via /api/auth/mobile,
     * then load /mobile-auth?customToken=... so the web page can sign in and create a session cookie.
     */
    private void fetchCustomTokenAndLoad(String idToken) {
        new Thread(() -> {
            try {
                URL url = URI.create(BASE_URL + "/api/auth/mobile").toURL();
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);

                String body = "{\"idToken\":\"" + idToken + "\"}";
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.getBytes("UTF-8"));
                }

                int responseCode = conn.getResponseCode();
                Log.d("GriscalAuth", "Mobile auth response: " + responseCode);

                if (responseCode == 200) {
                    java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    reader.close();

                    String json = sb.toString();
                    String customToken = null;
                    int start = json.indexOf("\"customToken\":\"");
                    if (start != -1) {
                        start += 15;
                        int end = json.indexOf("\"", start);
                        if (end != -1) customToken = json.substring(start, end);
                    }

                    if (customToken != null) {
                        Log.d("GriscalAuth", "Got custom token, loading /mobile-auth");
                        String finalToken = customToken;
                        runOnUiThread(() -> {
                            ReminderSyncService.start(WebAppActivity.this);
                            webView.loadUrl(BASE_URL + "/mobile-auth?customToken=" + finalToken);
                        });
                    } else {
                        Log.w("GriscalAuth", "No customToken in response, going to /login");
                        runOnUiThread(() -> webView.loadUrl(BASE_URL + "/login"));
                    }
                } else {
                    Log.w("GriscalAuth", "Mobile auth failed, going to /login");
                    runOnUiThread(() -> webView.loadUrl(BASE_URL + "/login"));
                }

                conn.disconnect();
            } catch (Exception e) {
                Log.e("GriscalAuth", "fetchCustomTokenAndLoad error: " + e.getMessage());
                runOnUiThread(() -> webView.loadUrl(BASE_URL));
            }
        }).start();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
            }
        }
    }

    private void requestExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (am != null && !am.canScheduleExactAlarms()) {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + getPackageName())));
            }
        }
    }

    private void requestBatteryOptimizationExemption() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
                } catch (Exception ignored) {}
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Re-sync on every resume so newly created events get scheduled
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            ReminderSyncService.start(this);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
