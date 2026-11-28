package com.tenaction.pagliai.service;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;

import androidx.core.app.NotificationCompat;

import com.tenaction.pagliai.R;
import com.tenaction.pagliai.agent.PagliCoreWebAgent;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Pagli AI Floating Bubble Service:
 * - 1-inch human-like walking animation across screen
 * - Mouth/lip movement sync while speaking Bengali
 * - Messenger Chat-Head style drag & long-press center Close button
 * - Continuous Voice Command Listener ("পাগলি")
 */
public class PagliFloatingBubbleService extends Service {

    private WindowManager windowManager;
    private View bubbleView;
    private View closeTargetView;
    private WindowManager.LayoutParams bubbleParams;
    private WindowManager.LayoutParams closeParams;

    private ImageView ivAvatar;
    private View mouthIndicator;
    private TextToSpeech tts;
    private SpeechRecognizer speechRecognizer;
    private PagliCoreWebAgent webAgent;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean isWalking = true;
    private int walkDirection = 1;
    private int screenWidth;
    private int screenHeight;

    private ObjectAnimator mouthAnimator;
    private ObjectAnimator walkBounceAnimator;

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundServiceNotification();

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(metrics);
        screenWidth = metrics.widthPixels;
        screenHeight = metrics.heightPixels;

        webAgent = new PagliCoreWebAgent();

        setupFloatingViews();
        setupWalkingAnimation();
        setupTextToSpeech();
        setupVoiceRecognizer();
    }

    private void startForegroundServiceNotification() {
        String channelId = "pagli_ai_bubble_channel";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    channelId, "Pagli AI Background Service", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
        Notification notification = new NotificationCompat.Builder(this, channelId)
                .setContentTitle("পাগলি এআই চালু আছে")
                .setContentText("বস, আমি ব্যাকগ্রাউন্ডে আপনার কমান্ডের জন্য অপেক্ষা করছি।")
                .setSmallIcon(android.R.drawable.sym_def_app_icon)
                .build();
        startForeground(101, notification);
    }

    private void setupFloatingViews() {
        LayoutInflater inflater = LayoutInflater.from(this);
        bubbleView = inflater.inflate(R.layout.layout_pagli_bubble, null);
        closeTargetView = inflater.inflate(R.layout.layout_close_target, null);

        ivAvatar = bubbleView.findViewById(R.id.ivPagliWalkingAvatar);
        mouthIndicator = bubbleView.findViewById(R.id.mouthSyncIndicator);

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        // Bubble Params (1-inch character)
        bubbleParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        bubbleParams.x = 50;
        bubbleParams.y = 300;

        // Center Close Button Params
        closeParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        closeParams.gravity = Gravity.CENTER;
        closeTargetView.setVisibility(View.GONE);

        windowManager.addView(closeTargetView, closeParams);
        windowManager.addView(bubbleView, bubbleParams);

        setupTouchAndDragLogic();
    }

    private void setupTouchAndDragLogic() {
        bubbleView.setOnLongClickListener(v -> {
            // Show Center Close Button when held down
            closeTargetView.setVisibility(View.VISIBLE);
            return true;
        });

        bubbleView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            private long touchDownTime;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        isWalking = false;
                        touchDownTime = System.currentTimeMillis();
                        initialX = bubbleParams.x;
                        initialY = bubbleParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();

                        // Show center close button if held for 500ms
                        handler.postDelayed(() -> {
                            if (System.currentTimeMillis() - touchDownTime >= 480) {
                                closeTargetView.setVisibility(View.VISIBLE);
                            }
                        }, 500);
                        return false;

                    case MotionEvent.ACTION_MOVE:
                        bubbleParams.x = initialX + (int) (event.getRawX() - initialTouchX);
                        bubbleParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(bubbleView, bubbleParams);

                        // Check if dragged near center close button
                        int centerX = screenWidth / 2;
                        int centerY = screenHeight / 2;
                        if (Math.abs(bubbleParams.x - centerX) < 160 && Math.abs(bubbleParams.y - centerY) < 160) {
                            closeTargetView.setScaleX(1.25f);
                            closeTargetView.setScaleY(1.25f);
                        } else {
                            closeTargetView.setScaleX(1.0f);
                            closeTargetView.setScaleY(1.0f);
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        int cX = screenWidth / 2;
                        int cY = screenHeight / 2;
                        if (closeTargetView.getVisibility() == View.VISIBLE &&
                                Math.abs(bubbleParams.x - cX) < 160 && Math.abs(bubbleParams.y - cY) < 160) {
                            // Close Pagli AI Floating Bubble
                            stopSelf();
                            return true;
                        }
                        closeTargetView.setVisibility(View.GONE);
                        isWalking = true;

                        // Tap action -> Trigger Voice Listening immediately
                        if (System.currentTimeMillis() - touchDownTime < 250) {
                            speak("জি বস, বলুন কী করতে হবে?");
                        }
                        return false;
                }
                return false;
            }
        });
    }

    private void setupWalkingAnimation() {
        // Human-like subtle step bounce & sway
        walkBounceAnimator = ObjectAnimator.ofFloat(ivAvatar, "translationY", 0f, -10f, 0f);
        walkBounceAnimator.setDuration(450);
        walkBounceAnimator.setRepeatCount(ValueAnimator.INFINITE);
        walkBounceAnimator.start();

        // Horizontal walking movement across screen
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isWalking && bubbleView != null) {
                    bubbleParams.x += (4 * walkDirection);
                    if (bubbleParams.x > screenWidth - 220) {
                        walkDirection = -1;
                        ivAvatar.setScaleX(-1f); // Turn left
                    } else if (bubbleParams.x < 20) {
                        walkDirection = 1;
                        ivAvatar.setScaleX(1f); // Turn right
                    }
                    try {
                        windowManager.updateViewLayout(bubbleView, bubbleParams);
                    } catch (Exception ignored) {}
                }
                handler.postDelayed(this, 60);
            }
        }, 60);
    }

    private void setupTextToSpeech() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("bn", "BD"));
                tts.setPitch(1.25f); // Sweet female Bengali voice tone
                tts.setSpeechRate(1.0f);

                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {
                        handler.post(() -> startMouthLipSync());
                    }

                    @Override
                    public void onDone(String utteranceId) {
                        handler.post(() -> {
                            stopMouthLipSync();
                            startListening();
                        });
                    }

                    @Override
                    public void onError(String utteranceId) {
                        handler.post(() -> stopMouthLipSync());
                    }
                });

                speak("আসসালামু আলাইকুম বস! পাগলি এআই চালু হয়ে গেছে।");
            }
        });
    }

    private void startMouthLipSync() {
        mouthIndicator.setVisibility(View.VISIBLE);
        mouthAnimator = ObjectAnimator.ofFloat(mouthIndicator, "scaleY", 0.4f, 2.2f, 0.5f);
        mouthAnimator.setDuration(180);
        mouthAnimator.setRepeatCount(ValueAnimator.INFINITE);
        mouthAnimator.start();
    }

    private void stopMouthLipSync() {
        if (mouthAnimator != null) mouthAnimator.cancel();
        mouthIndicator.setVisibility(View.GONE);
    }

    private void speak(String text) {
        if (tts != null) {
            Bundle params = new Bundle();
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "PAGLI_UTTERANCE");
        }
    }

    private void setupVoiceRecognizer() {
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onError(int error) {
                    handler.postDelayed(() -> startListening(), 1500);
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        handleVoiceCommand(matches.get(0));
                    }
                    handler.postDelayed(() -> startListening(), 1000);
                }

                @Override public void onPartialResults(Bundle partialResults) {}
                @Override public void onEvent(int eventType, Bundle params) {}
            });
        }
    }

    private void startListening() {
        if (speechRecognizer != null) {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD");
            try {
                speechRecognizer.startListening(intent);
            } catch (Exception ignored) {}
        }
    }

    private void handleVoiceCommand(String command) {
        String cmd = command.toLowerCase();
        PagliAccessibilityService accService = PagliAccessibilityService.getInstance();

        if (cmd.contains("হোম") || cmd.contains("home")) {
            if (accService != null) accService.goHome();
            speak("জি বস, হোম স্ক্রিনে চলে এসেছি।");
        } else if (cmd.contains("ব্যাক") || cmd.contains("back")) {
            if (accService != null) accService.goBack();
            speak("জি বস, ব্যাকে গেলাম।");
        } else if (cmd.contains("খুঁজে আনো") || cmd.contains("সার্চ") || cmd.contains("search") || cmd.contains("দাও")) {
            speak("ঠিক আছে বস, আমি ব্যাকগ্রাউন্ডে ওয়েবসাইট খুঁজে তথ্য নিয়ে আসছি।");
            webAgent.executeBackgroundWebTask(command, new PagliCoreWebAgent.AgentCallback() {
                @Override
                public void onResult(String spokenReply, String rawData) {
                    speak(spokenReply);
                }

                @Override
                public void onError(String errorMessage) {
                    speak(errorMessage);
                }
            });
        } else if (cmd.contains("পাগলি")) {
            speak("জি বস, আমি শুনছি! কী করতে হবে বলুন?");
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (bubbleView != null) windowManager.removeView(bubbleView);
        if (closeTargetView != null) windowManager.removeView(closeTargetView);
        if (tts != null) tts.shutdown();
        if (speechRecognizer != null) speechRecognizer.destroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
