package com.tenaction.pagliai.agent;

import android.os.Handler;
import android.os.Looper;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Catalog 1 Implementation:
 * Central Android AI Brain connecting Web Browser, Search, E-commerce, Database & Automation Tools
 */
public class PagliCoreWebAgent {

    public interface AgentCallback {
        void onResult(String spokenReply, String rawData);
        void onError(String errorMessage);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AgentPerformanceMetrics metrics = AgentPerformanceMetrics.getInstance();

    public void executeBackgroundWebTask(String query, AgentCallback callback) {
        long startTime = System.currentTimeMillis();
        executor.execute(() -> {
            try {
                String encodedQuery = URLEncoder.encode(query, "UTF-8");
                // DuckDuckGo Instant Answer / Lite Web Retrieval in Background
                URL url = new URL("https://api.duckduckgo.com/?q=" + encodedQuery + "&format=json&no_html=1");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                reader.close();

                String response = sb.toString();
                long latency = System.currentTimeMillis() - startTime;
                metrics.recordTask(true, latency, query);

                String summary = parseQuickSummary(response, query);
                mainHandler.post(() -> callback.onResult(summary, response));

            } catch (Exception e) {
                long latency = System.currentTimeMillis() - startTime;
                metrics.recordTask(false, latency, query);
                mainHandler.post(() -> callback.onError("বস, ওয়েবসাইট থেকে তথ্য আনতে একটু সমস্যা হয়েছে: " + e.getMessage()));
            }
        });
    }

    private String parseQuickSummary(String json, String query) {
        if (json.contains(""AbstractText":"") && !json.contains(""AbstractText":""")) {
            int start = json.indexOf(""AbstractText":"") + 16;
            int end = json.indexOf(""", start);
            if (end > start) {
                return "বস, ইন্টারনেট খুঁজে পেয়েছি: " + json.substring(start, end);
            }
        }
        return "বস, '" + query + "' সম্পর্কে ব্যাকগ্রাউন্ড ওয়েব সার্চ সম্পন্ন হয়েছে।";
    }
}
