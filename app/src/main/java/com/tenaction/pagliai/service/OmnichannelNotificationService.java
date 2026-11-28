package com.tenaction.pagliai.service;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import com.tenaction.pagliai.agent.AgentPerformanceMetrics;
import com.tenaction.pagliai.agent.OmniChannelRouterAgent;

/**
 * Catalog 2 Background Listener for WhatsApp, Messenger, Instagram, LINE & Telegram
 */
public class OmnichannelNotificationService extends NotificationListenerService {

    private final OmniChannelRouterAgent routerAgent = new OmniChannelRouterAgent();

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if (!routerAgent.isSupportedChannel(pkg)) return;

        Bundle extras = sbn.getNotification().extras;
        if (extras == null) return;

        String sender = extras.getString(Notification.EXTRA_TITLE, "Customer");
        CharSequence textSeq = extras.getCharSequence(Notification.EXTRA_TEXT);
        if (textSeq == null) return;

        String messageText = textSeq.toString();
        String channelName = routerAgent.getChannelName(pkg);

        // Process incoming customer message & record performance metric
        String reply = routerAgent.generateAutoResponse(channelName, sender, messageText);
        AgentPerformanceMetrics.getInstance().recordTask(true, 120, channelName + ": " + sender);
    }
}
