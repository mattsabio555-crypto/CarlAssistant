package com.tutormer.carlassistant;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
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
import java.util.ArrayList;
import java.util.Locale;

public class CarlService extends Service implements RecognitionListener {
    private static final String CHANNEL_ID = "CarlVoiceChannel";
    private SpeechRecognizer speechRecognizer;
    private Intent recognizerIntent;
    private TextToSpeech tts;
    private Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean isTriggered = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Carl AI escuchando")
                .setContentText("Di 'Carl' o 'Gemini' para activar")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .build();
        startForeground(1, notification);

        initTTS();
        initRecognizer();
        startListening();
    }

    private void initTTS() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("es", "ES"));
                tts.setPitch(0.75f);
                tts.setSpeechRate(1.05f);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {}
                    @Override public void onError(String utteranceId) { launchGemini(); }
                    @Override
                    public void onDone(String utteranceId) {
                        if ("CARL_REPLY".equals(utteranceId)) {
                            launchGemini();
                        }
                    }
                });
            }
        });
    }

    private void initRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(this);
        recognizerIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES");
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
    }

    private void startListening() {
        mainHandler.post(() -> {
            if (isTriggered) return;
            try {
                muteBeep(true);
                speechRecognizer.cancel();
                speechRecognizer.startListening(recognizerIntent);
            } catch (Exception ignored) {}
        });
    }

    private void muteBeep(boolean mute) {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION,
                        mute ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
            }
        } catch (Exception ignored) {}
    }

    private void checkText(ArrayList<String> matches) {
        if (matches == null || isTriggered) return;
        for (String text : matches) {
            String lower = text.toLowerCase(Locale.ROOT).trim();
            if (lower.contains("carl") || lower.contains("gemini") || lower.contains("gemi") || lower.equals("ia") || lower.contains(" ia")) {
                isTriggered = true;
                speechRecognizer.cancel();
                muteBeep(false);
                Bundle params = new Bundle();
                params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "CARL_REPLY");
                tts.speak("Te escucho", TextToSpeech.QUEUE_FLUSH, params, "CARL_REPLY");
                return;
            }
        }
    }

    private void launchGemini() {
        mainHandler.post(() -> {
            try {
                Intent assistIntent = new Intent(Intent.ACTION_VOICE_COMMAND);
                assistIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(assistIntent);
            } catch (Exception e) {
                try {
                    Intent fallback = new Intent(Intent.ACTION_ASSIST);
                    fallback.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(fallback);
                } catch (Exception ignored) {}
            }
            mainHandler.postDelayed(() -> {
                isTriggered = false;
                startListening();
            }, 4000);
        });
    }

    @Override public void onReadyForSpeech(Bundle params) { mainHandler.postDelayed(() -> muteBeep(false), 300); }
    @Override public void onBeginningOfSpeech() {}
@Override public void onRmsChanged(float rmsdB) {}
@Override public void onBufferReceived(byte[] buffer) {}
@Override public void onEndOfSpeech() {}
@Override
public void onError(int error) {
if (!isTriggered) {
mainHandler.postDelayed(this::startListening, 350);
}
}
@Override
public void onResults(Bundle results) {
checkText(results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION));
if (!isTriggered) startListening();
}
@Override
public void onPartialResults(Bundle partialResults) {
checkText(partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION));
}
@Override public void onEvent(int eventType, Bundle params) {}
private void createNotificationChannel() {
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Carl Voice Service", NotificationManager.IMPORTANCE_LOW);
NotificationManager manager = getSystemService(NotificationManager.class);
if (manager != null) manager.createNotificationChannel(channel);
}
}
@Override
public void onDestroy() {
if (speechRecognizer != null) speechRecognizer.destroy();
if (tts != null) tts.shutdown();
super.onDestroy();
}
@Override
public IBinder onBind(Intent intent) { return null; }
}
