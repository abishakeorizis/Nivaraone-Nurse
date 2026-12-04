package com.nivaraone.nurse.ui.auth;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.webkit.WebSettings;
import android.webkit.WebView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.ui.home.MainActivity;
import com.nivaraone.nurse.utils.SessionManager;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class SplashActivity extends AppCompatActivity {

    private static final String TAG = "SplashActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        WebView webView = findViewById(R.id.webViewSplash);
        if (webView != null) {
            setupAnimatedSvgWebView(webView);
        }

        new Handler(Looper.getMainLooper()).postDelayed(this::navigateNext, 3000);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupAnimatedSvgWebView(WebView webView) {
        try {
            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);

            webView.setBackgroundColor(0x00000000);
            webView.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
            webView.setVerticalScrollBarEnabled(false);
            webView.setHorizontalScrollBarEnabled(false);

            String svgString = loadSvgContentFromAssets("loading.svg");
            if (svgString != null && !svgString.isEmpty()) {
                String htmlData = "<!DOCTYPE html><html><head>" +
                        "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no\" />" +
                        "<style>" +
                        "html, body { margin:0; padding:0; width:100%; height:100%; overflow:hidden; background-color:#ffffff; display:flex; justify-content:center; align-items:center; }" +
                        "svg { width:100%; height:100%; object-fit:cover; display:block; }" +
                        "</style></head><body>" + svgString + "</body></html>";

                webView.loadDataWithBaseURL("file:///android_asset/", htmlData, "text/html", "UTF-8", null);
            } else {
                webView.loadUrl("file:///android_asset/loading.svg");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error setting up splash animation", e);
        }
    }

    private String loadSvgContentFromAssets(String fileName) {
        try (InputStream is = getAssets().open(fileName)) {
            byte[] buffer = new byte[is.available()];
            int bytesRead = is.read(buffer);
            if (bytesRead > 0) {
                return new String(buffer, 0, bytesRead, StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to load SVG asset: " + fileName, e);
        }
        return null;
    }

    private void navigateNext() {
        if (isFinishing() || isDestroyed()) return;

        SessionManager session = new SessionManager(this);
        FirebaseAuth auth = FirebaseAuth.getInstance();

        Intent intent;
        if (auth.getCurrentUser() != null && session.isLoggedIn() && !TextUtils.isEmpty(session.getNursePhone()) && session.getNursePhone().trim().length() >= 10) {
            intent = new Intent(this, MainActivity.class);
        } else {
            intent = new Intent(this, LoginActivity.class);
        }
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
