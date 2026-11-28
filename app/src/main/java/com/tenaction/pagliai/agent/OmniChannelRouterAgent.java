package com.tenaction.pagliai.agent;

import java.util.HashMap;
import java.util.Map;

/**
 * Catalog 2 Implementation:
 * Omni AI Service Agent for Customer & Personal Chat Handling across Messenger, WhatsApp, IG, etc.
 */
public class OmniChannelRouterAgent {

    private final Map<String, String> supportedChannels = new HashMap<>();

    public OmniChannelRouterAgent() {
        supportedChannels.put("com.whatsapp", "WhatsApp");
        supportedChannels.put("com.whatsapp.w4b", "WhatsApp Business");
        supportedChannels.put("com.facebook.orca", "Messenger");
        supportedChannels.put("com.instagram.android", "Instagram");
        supportedChannels.put("jp.naver.line.android", "LINE");
        supportedChannels.put("org.telegram.messenger", "Telegram");
    }

    public boolean isSupportedChannel(String packageName) {
        return supportedChannels.containsKey(packageName);
    }

    public String getChannelName(String packageName) {
        return supportedChannels.getOrDefault(packageName, "Unknown App");
    }

    public String generateAutoResponse(String channel, String sender, String incomingText) {
        String lower = incomingText.toLowerCase();
        if (lower.contains("price") || lower.contains("dam") || lower.contains("দাম") || lower.contains("জার্সি")) {
            return "হ্যালো " + sender + "! টেন অ্যাকশন (Ten Action) থেকে পাগলি এআই বলছি। আমাদের সব ক্লাব ও রেট্রো জার্সির আপডেট প্রাইস জানতে আপনার পছন্দের ডিজাইনটি বলুন, বস একটু পরই কনফার্ম করবেন।";
        }
        return "হ্যালো " + sender + ", আমি বসের পার্সোনাল অ্যাসিস্ট্যান্ট পাগলি এআই। আপনার মেসেজটি নোট করা হয়েছে।";
    }
}
