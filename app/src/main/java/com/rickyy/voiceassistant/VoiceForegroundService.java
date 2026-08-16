package com.rickyy.voiceassistant;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.rickyy.voiceassistant.models.AiRequest;
import com.rickyy.voiceassistant.models.AiResponse;
import com.rickyy.voiceassistant.models.CommandResponse;

import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class VoiceForegroundService extends Service {

    private static final String TAG = "RickyyVoiceService";

    public static final String CHANNEL_ID = "rickyy_voice_channel_v2";
    public static final int NOTIFICATION_ID = 1001;

    public static final String ACTION_PAUSE_LISTENING =
            "com.rickyy.voiceassistant.PAUSE_LISTENING";

    public static final String ACTION_RESUME_LISTENING =
            "com.rickyy.voiceassistant.RESUME_LISTENING";

    private static final long CONVERSATION_TIMEOUT_MS = 30000L;
    private static final long WAKE_RESTART_DELAY_MS = 1800L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private SpeechRecognizer speechRecognizer;
    private Intent speechIntent;
    private TextToSpeech textToSpeech;
    private Call<AiResponse> activeAiCall;
    private AudioManager audioManager;
    private AssistantCommandRouter commandRouter;
    private CalculatorManager calculatorManager;
    private TimerManager timerManager;
    private StopwatchManager stopwatchManager;
    private NotesManager notesManager;
    private MemoryManager memoryManager;
    private ReminderManager reminderManager;
    private WeatherManager weatherManager;
    private NewsManager newsManager;
    private TranslationManager translationManager;
    private CurrencyManager currencyManager;
    private KnowledgeManager knowledgeManager;

    private boolean isListening;
    private boolean isPaused;
    private boolean isSpeaking;
    private boolean isAiRequestRunning;
    private boolean waitingForQuestion;
    private int consecutiveErrors;
    private boolean conversationMode;
    private long conversationEndsAt;
    private int previousSystemVolume = -1;

    private final Runnable conversationTimeoutRunnable = () -> {
        conversationMode = false;
        conversationEndsAt = 0L;
        waitingForQuestion = false;
        stopRecognition();
        updateNotification("Listening for “Hey Baby”");
        scheduleRestart(900L);
    };

    private final Runnable restartRunnable = this::startListening;

    @Override
    public void onCreate() {
        super.onCreate();

        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        commandRouter = new AssistantCommandRouter(this);
        calculatorManager = new CalculatorManager();
        timerManager = new TimerManager(this);
        stopwatchManager = new StopwatchManager();
        notesManager = new NotesManager(this);
        memoryManager = new MemoryManager(this);
        reminderManager = new ReminderManager(this);
        weatherManager = new WeatherManager();
        newsManager = new NewsManager();
        translationManager = new TranslationManager();
        currencyManager = new CurrencyManager();
        knowledgeManager = new KnowledgeManager();

        createNotificationChannel();
        startForeground(NOTIFICATION_ID, createNotification(
                "Listening for “Hey Baby”"
        ));

        initializeTextToSpeech();

        if (hasMicrophonePermission()) {
            initializeSpeechRecognizer();
        } else {
            updateNotification("Microphone permission required");
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(
            Intent intent,
            int flags,
            int startId
    ) {
        if (!hasMicrophonePermission()) {
            updateNotification("Microphone permission required");
            stopSelf();
            return START_NOT_STICKY;
        }

        String action = intent == null ? null : intent.getAction();

        if (ACTION_PAUSE_LISTENING.equals(action)) {
            pauseRecognition();
            return START_STICKY;
        }

        if (ACTION_RESUME_LISTENING.equals(action)) {
            isPaused = false;
            conversationMode = false;
            conversationEndsAt = 0L;
            waitingForQuestion = false;
            handler.removeCallbacks(conversationTimeoutRunnable);
            scheduleRestart(900L);
            return START_STICKY;
        }

        isPaused = false;
        scheduleRestart(700L);
        return START_STICKY;
    }

    private boolean hasMicrophonePermission() {
        return ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED;
    }

    private void initializeTextToSpeech() {
        textToSpeech = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS) {
                return;
            }

            int languageResult = textToSpeech.setLanguage(
                    new Locale("en", "IN")
            );

            if (languageResult == TextToSpeech.LANG_MISSING_DATA
                    || languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                return;
            }

            textToSpeech.setSpeechRate(1.05f);
            textToSpeech.setPitch(1.0f);

            textToSpeech.setOnUtteranceProgressListener(
                    new UtteranceProgressListener() {
                        @Override
                        public void onStart(String utteranceId) {
                            isSpeaking = true;
                        }

                        @Override
                        public void onDone(String utteranceId) {
                            isSpeaking = false;
                            handler.post(() -> {
                                if (conversationMode) {
                                    if (!hasConversationTimeRemaining()) {
                                        conversationTimeoutRunnable.run();
                                        return;
                                    }
                                    waitingForQuestion = true;
                                    scheduleRestart(650L);
                                } else {
                                    scheduleRestart(WAKE_RESTART_DELAY_MS);
                                }
                            });
                        }

                        @Override
                        public void onError(String utteranceId) {
                            isSpeaking = false;
                            handler.post(() -> {
                                if (conversationMode
                                        && !hasConversationTimeRemaining()) {
                                    conversationTimeoutRunnable.run();
                                    return;
                                }
                                waitingForQuestion = conversationMode;
                                scheduleRestart(900L);
                            });
                        }
                    }
            );
        });
    }

    private void initializeSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("Speech recognition unavailable");
            stopSelf();
            return;
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);

        speechIntent = new Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        );

        speechIntent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        );
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                "en-IN"
        );
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                "en-IN"
        );
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                true
        );
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                1
        );
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_PREFER_OFFLINE,
                false
        );
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                700L
        );
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                500L
        );

        speechRecognizer.setRecognitionListener(
                new RecognitionListener() {
                    @Override
                    public void onReadyForSpeech(Bundle params) {
                        consecutiveErrors = 0;
                        restoreSystemSoundSoon();
                    }

                    @Override
                    public void onBeginningOfSpeech() {
                    }

                    @Override
                    public void onRmsChanged(float rmsdB) {
                    }

                    @Override
                    public void onBufferReceived(byte[] buffer) {
                    }

                    @Override
                    public void onEndOfSpeech() {
                        isListening = false;
                    }

                    @Override
                    public void onError(int error) {
                        isListening = false;
                        restoreSystemSound();

                        Log.w(
                                TAG,
                                "SpeechRecognizer error=" + error
                                        + ", paused=" + isPaused
                                        + ", speaking=" + isSpeaking
                                        + ", waitingForQuestion=" + waitingForQuestion
                        );

                        if (isPaused || isSpeaking || isAiRequestRunning) {
                            return;
                        }

                        consecutiveErrors++;

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                                && error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED) {
                            Log.w(TAG, "Recognition service disconnected. Recreating recognizer.");
                            recreateSpeechRecognizer(900L);
                            return;
                        }

                        long delay;

                        if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                            delay = 1800L;
                        } else if (error == SpeechRecognizer.ERROR_NO_MATCH
                                || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            delay = waitingForQuestion ? 700L : 1800L;
                        } else {
                            delay = Math.min(
                                    3500L,
                                    1000L + (consecutiveErrors * 400L)
                            );
                        }

                        if (conversationMode
                                && !hasConversationTimeRemaining()) {
                            conversationTimeoutRunnable.run();
                            return;
                        }

                        scheduleRestart(delay);
                    }

                    @Override
                    public void onResults(Bundle results) {
                        isListening = false;
                        restoreSystemSound();
                        consecutiveErrors = 0;

                        ArrayList<String> matches =
                                results.getStringArrayList(
                                        SpeechRecognizer.RESULTS_RECOGNITION
                                );

                        if (matches == null || matches.isEmpty()) {
                            scheduleRestart(waitingForQuestion
                                    ? 700L
                                    : 1600L);
                            return;
                        }

                        String spokenText = matches.get(0)
                                .toLowerCase(Locale.ROOT)
                                .trim();

                        Log.i(
                                TAG,
                                "Recognized: \"" + spokenText
                                        + "\" conversationMode="
                                        + conversationMode
                                        + " waitingForQuestion="
                                        + waitingForQuestion
                        );

                        if (spokenText.isEmpty()) {
                            scheduleRestart(1200L);
                            return;
                        }

                        handleRecognizedText(spokenText);
                    }

                    @Override
                    public void onPartialResults(Bundle partialResults) {
                        if (waitingForQuestion) {
                            return;
                        }

                        ArrayList<String> matches =
                                partialResults.getStringArrayList(
                                        SpeechRecognizer.RESULTS_RECOGNITION
                                );

                        if (matches == null || matches.isEmpty()) {
                            return;
                        }

                        String partialText = matches.get(0)
                                .toLowerCase(Locale.ROOT)
                                .trim();

                        // IMPORTANT: Do not stop the recognizer when the wake word
                        // appears in PARTIAL results. In background mode Android
                        // often reports a partial result such as "hey baby" before
                        // the user finishes saying "open whatsapp". Stopping here
                        // loses the actual command. Let onResults() receive the
                        // complete utterance and extract the text after the wake word.
                        if (containsWakeWord(partialText)) {
                            Log.d(TAG, "Wake word detected in partial result; waiting for full command");
                        }
                    }

                    @Override
                    public void onEvent(int eventType, Bundle params) {
                    }
                }
        );
    }

    private void handleRecognizedText(String spokenText) {
        if (!conversationMode) {
            if (containsWakeWord(spokenText)) {
                beginConversationSession();
                updateNotification("Conversation active for 30 seconds");

                String inlineCommand = extractCommandAfterWakeWord(spokenText);

                if (!inlineCommand.isEmpty()) {
                    waitingForQuestion = false;
                    Log.i(TAG, "Wake word + inline command: " + inlineCommand);
                    processQuestion(inlineCommand);
                } else {
                    waitingForQuestion = true;
                    speak("Yes darling, cheppu");
                }
            } else {
                scheduleRestart(WAKE_RESTART_DELAY_MS);
            }
            return;
        }

        if (!hasConversationTimeRemaining()) {
            conversationTimeoutRunnable.run();
            return;
        }

        if (!waitingForQuestion) {
            waitingForQuestion = true;
            scheduleRestart(650L);
            return;
        }

        waitingForQuestion = false;
        processQuestion(spokenText);
    }

    private String extractCommandAfterWakeWord(String text) {
        if (text == null) {
            return "";
        }

        String normalized = text.toLowerCase(Locale.ROOT).trim();
        String[] wakeWords = {
                "hey baby",
                "hai baby",
                "hi baby",
                "hey babi",
                "hey bebe",
                "baby"
        };

        for (String wakeWord : wakeWords) {
            int index = normalized.indexOf(wakeWord);
            if (index >= 0) {
                return normalized
                        .substring(index + wakeWord.length())
                        .replaceFirst("^[,\\s:-]+", "")
                        .trim();
            }
        }

        return "";
    }

    private void beginConversationSession() {
        conversationMode = true;
        conversationEndsAt =
                SystemClock.elapsedRealtime()
                        + CONVERSATION_TIMEOUT_MS;

        handler.removeCallbacks(conversationTimeoutRunnable);
        handler.postDelayed(
                conversationTimeoutRunnable,
                CONVERSATION_TIMEOUT_MS
        );
    }

    private boolean hasConversationTimeRemaining() {
        return conversationMode
                && conversationEndsAt > 0L
                && SystemClock.elapsedRealtime() < conversationEndsAt;
    }

    private boolean containsWakeWord(String text) {
        return text.contains("hey baby")
                || text.contains("hai baby")
                || text.contains("hi baby")
                || text.contains("hey babi")
                || text.contains("hey bebe")
                || text.equals("baby");
    }

    private void processQuestion(String question) {
        if (isAiRequestRunning) {
            return;
        }

        String cleanQuestion = question == null ? "" : question.trim();

        if (cleanQuestion.isEmpty()) {
            respondLocally(
                    cleanQuestion,
                    "Naku question vinapadaledhu. Malli cheppu."
            );
            return;
        }

        String normalized = cleanQuestion.toLowerCase(Locale.ROOT);

        if (normalized.contains("your name")
                || normalized.contains("nee peru")
                || normalized.contains("what is your name")) {
            respondLocally(
                    cleanQuestion,
                    "My name is Baby. I am your personal voice assistant."
            );
            return;
        }

        if (normalized.contains("how are you")
                || normalized.contains("ela unnav")
                || normalized.contains("yela unnav")) {
            respondLocally(
                    cleanQuestion,
                    "I am doing great darling. Nuvvu ela unnav?"
            );
            return;
        }

        if (normalized.equals("hello")
                || normalized.equals("hi")
                || normalized.equals("hey")) {
            respondLocally(
                    cleanQuestion,
                    "Hello darling. How can I help you?"
            );
            return;
        }

        if (calculatorManager != null
                && calculatorManager.isCalculatorCommand(normalized)) {
            respondLocally(
                    cleanQuestion,
                    calculatorManager.calculate(cleanQuestion)
            );
            return;
        }

        if (timerManager != null
                && timerManager.isTimerCommand(normalized)) {
            respondLocally(
                    cleanQuestion,
                    timerManager.handleTimerCommand(cleanQuestion)
            );
            return;
        }

        if (stopwatchManager != null
                && stopwatchManager.isStopwatchCommand(normalized)) {
            respondLocally(
                    cleanQuestion,
                    stopwatchManager.handleStopwatchCommand(cleanQuestion)
            );
            return;
        }

        if (notesManager != null
                && notesManager.isNotesCommand(normalized)) {
            respondLocally(
                    cleanQuestion,
                    notesManager.handleCommand(cleanQuestion)
            );
            return;
        }

        if (memoryManager != null
                && memoryManager.isMemoryCommand(normalized)) {
            respondLocally(
                    cleanQuestion,
                    memoryManager.handleCommand(cleanQuestion)
            );
            return;
        }

        if (reminderManager != null
                && reminderManager.isReminderCommand(normalized)) {
            respondLocally(
                    cleanQuestion,
                    reminderManager.handleCommand(cleanQuestion)
            );
            return;
        }

        if (handleBackgroundOnlineCommand(cleanQuestion, normalized)) {
            return;
        }

        AssistantCommandRouter.CommandResult commandResult =
                commandRouter == null
                        ? null
                        : commandRouter.resolveCommand(cleanQuestion);

        if (commandResult != null) {
            Log.i(TAG, "Executing LOCAL device command: " + cleanQuestion);

            boolean executed = commandResult.execute();

            Log.i(
                    TAG,
                    "LOCAL command result=" + executed
                            + " command=\"" + cleanQuestion + "\""
            );

            respondLocally(
                    cleanQuestion,
                    executed
                            ? commandResult.getSuccessMessage()
                            : commandResult.getFailureMessage()
            );
            return;
        }

        if (looksLikeLocalDeviceCommand(normalized)) {
            classifyRemoteCommand(cleanQuestion);
            return;
        }

        Log.i(TAG, "No local command matched. Sending to AI: " + cleanQuestion);
        askAi(cleanQuestion);
    }

    private boolean looksLikeLocalDeviceCommand(String command) {
        if (command == null || command.trim().isEmpty()) {
            return false;
        }

        String value = command.toLowerCase(Locale.ROOT);

        return value.contains("open")
                || value.contains("launch")
                || value.contains("start app")
                || value.contains("close")
                || value.contains("call")
                || value.contains("hang up")
                || value.contains("hangup")
                || value.contains("cut")
                || value.contains("sms")
                || value.contains("message")
                || value.contains("text")
                || value.contains("whatsapp")
                || value.contains("camera")
                || value.contains("gallery")
                || value.contains("settings")
                || value.contains("flash")
                || value.contains("wifi")
                || value.contains("bluetooth");
    }

    private void respondLocally(String question, String answer) {
        String safeAnswer = answer == null || answer.trim().isEmpty()
                ? "Sorry darling, command complete avvaledu."
                : answer.trim();

        sendResultToActivity(question, safeAnswer);
        updateNotification("Speaking...");
        speak(safeAnswer);
    }

    private boolean handleBackgroundOnlineCommand(
            String originalQuestion,
            String normalized
    ) {
        if (weatherManager != null
                && weatherManager.isWeatherCommand(normalized)) {
            isAiRequestRunning = true;
            updateNotification("Checking weather...");
            weatherManager.handleCommand(
                    originalQuestion,
                    createBackgroundOnlineCallback(originalQuestion, false)
            );
            return true;
        }

        if (newsManager != null
                && newsManager.isNewsCommand(normalized)) {
            isAiRequestRunning = true;
            updateNotification("Getting news...");
            newsManager.handleCommand(
                    originalQuestion,
                    createBackgroundOnlineCallback(originalQuestion, false)
            );
            return true;
        }

        if (translationManager != null
                && translationManager.isTranslationCommand(normalized)) {
            isAiRequestRunning = true;
            updateNotification("Translating...");
            translationManager.handleCommand(
                    originalQuestion,
                    createBackgroundOnlineCallback(originalQuestion, false)
            );
            return true;
        }

        if (currencyManager != null
                && currencyManager.isCurrencyCommand(normalized)) {
            isAiRequestRunning = true;
            updateNotification("Converting currency...");
            currencyManager.handleCommand(
                    originalQuestion,
                    createBackgroundOnlineCallback(originalQuestion, false)
            );
            return true;
        }

        if (knowledgeManager != null
                && knowledgeManager.isKnowledgeCommand(normalized)) {
            isAiRequestRunning = true;
            updateNotification("Searching knowledge...");
            knowledgeManager.handleCommand(
                    originalQuestion,
                    createBackgroundOnlineCallback(originalQuestion, true)
            );
            return true;
        }

        return false;
    }

    private OnlineResultCallback createBackgroundOnlineCallback(
            String originalQuestion,
            boolean fallbackToAi
    ) {
        return new OnlineResultCallback() {
            @Override
            public void onSuccess(String answer) {
                handler.post(() -> {
                    isAiRequestRunning = false;
                    respondLocally(originalQuestion, answer);
                });
            }

            @Override
            public void onError(String message) {
                handler.post(() -> {
                    isAiRequestRunning = false;

                    if (fallbackToAi) {
                        askAi(originalQuestion);
                    } else {
                        respondLocally(originalQuestion, message);
                    }
                });
            }
        };
    }

    private void classifyRemoteCommand(String question) {
        if (isAiRequestRunning) return;
        isAiRequestRunning = true;
        updateNotification("Understanding command...");
        AiApiClient.getApiService().classifyCommand(new AiRequest(question))
                .enqueue(new Callback<CommandResponse>() {
                    @Override public void onResponse(@NonNull Call<CommandResponse> call, @NonNull Response<CommandResponse> response) {
                        isAiRequestRunning = false;
                        CommandResponse result = response.body();
                        if (!response.isSuccessful() || result == null || !result.isSuccess()) {
                            respondLocally(question, "Command ni execute cheyyalekapoyanu.");
                            return;
                        }
                        boolean executed = executeRemoteCommand(result);
                        if (executed) {
                            respondLocally(question, successFor(result));
                        } else if ("NONE".equalsIgnoreCase(result.getAction()) && result.getAnswer() != null && !result.getAnswer().trim().isEmpty()) {
                            respondLocally(question, result.getAnswer());
                        } else {
                            respondLocally(question, "Aa command ki required action execute avvaledu.");
                        }
                    }
                    @Override public void onFailure(@NonNull Call<CommandResponse> call, @NonNull Throwable throwable) {
                        isAiRequestRunning = false;
                        Log.e(TAG, "Remote command classification failed", throwable);
                        respondLocally(question, "Command server connect avvatledu. HTTPS server URL check cheyyi.");
                    }
                });
    }

    private boolean executeRemoteCommand(CommandResponse r) {
        String action = r.getAction() == null ? "NONE" : r.getAction().toUpperCase(Locale.ROOT);
        String target = r.getTarget() == null ? "" : r.getTarget().trim();
        String message = r.getMessage() == null ? "" : r.getMessage().trim();
        switch (action) {
            case "OPEN_APP": return commandRouterAction(() -> commandRouter.resolveCommand("open " + target));
            case "CALL_CONTACT": return commandRouterAction(() -> commandRouter.resolveCommand("call " + target));
            case "SEND_SMS": return commandRouterAction(() -> commandRouter.resolveCommand(target + " ki sms send cheai " + message));
            case "SEND_WHATSAPP": return commandRouterAction(() -> commandRouter.resolveCommand(target + " ki whatsapp lo " + message + " ani send cheai"));
            case "END_CALL": return commandRouterAction(() -> commandRouter.resolveCommand("cut call"));
            case "HOME": return commandRouterAction(() -> commandRouter.resolveCommand("go home"));
            case "FLASHLIGHT_ON": return commandRouterAction(() -> commandRouter.resolveCommand("flashlight on"));
            case "FLASHLIGHT_OFF": return commandRouterAction(() -> commandRouter.resolveCommand("flashlight off"));
            case "CAMERA": return commandRouterAction(() -> commandRouter.resolveCommand("open camera"));
            case "SELFIE": return commandRouterAction(() -> commandRouter.resolveCommand("take a selfie"));
            case "GALLERY": return commandRouterAction(() -> commandRouter.resolveCommand("open gallery"));
            case "SETTINGS": return commandRouterAction(() -> commandRouter.resolveCommand("open settings"));
            case "WIFI_SETTINGS": return commandRouterAction(() -> commandRouter.resolveCommand("wifi settings"));
            case "BLUETOOTH_SETTINGS": return commandRouterAction(() -> commandRouter.resolveCommand("bluetooth settings"));
            case "PLAY_MUSIC": return commandRouterAction(() -> commandRouter.resolveCommand("play " + target));
            case "SET_VOLUME": return commandRouterAction(() -> commandRouter.resolveCommand("set volume to " + (r.getVolume() == null ? 50 : r.getVolume()) + " percent"));
            case "OPEN_PLAY_STORE": return commandRouterAction(() -> commandRouter.resolveCommand("open play store"));
            default: return false;
        }
    }

    private boolean commandRouterAction(java.util.function.Supplier<AssistantCommandRouter.CommandResult> supplier) {
        AssistantCommandRouter.CommandResult result = supplier.get();
        return result != null && result.execute();
    }

    private String successFor(CommandResponse r) {
        String action = r.getAction() == null ? "" : r.getAction().toUpperCase(Locale.ROOT);
        switch (action) {
            case "OPEN_APP": return "Opening " + r.getTarget();
            case "CALL_CONTACT": return "Calling " + r.getTarget();
            case "SEND_SMS": return "SMS sent to " + r.getTarget();
            case "SEND_WHATSAPP": return "WhatsApp message prepared for " + r.getTarget();
            case "END_CALL": return "Call ended";
            case "HOME": return "Going home";
            default: return "Done";
        }
    }

    private void askAi(String question) {
        if (isAiRequestRunning) {
            return;
        }

        isAiRequestRunning = true;
        updateNotification("Thinking...");

        activeAiCall = AiApiClient
                .getApiService()
                .askAssistant(new AiRequest(question));

        activeAiCall.enqueue(new Callback<AiResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AiResponse> call,
                    @NonNull Response<AiResponse> response
            ) {
                isAiRequestRunning = false;
                activeAiCall = null;

                if (!response.isSuccessful()
                        || response.body() == null
                        || response.body().getAnswer() == null
                        || response.body().getAnswer().trim().isEmpty()) {
                    handleAiError(
                            question,
                            "AI server returned an invalid response."
                    );
                    return;
                }

                String answer = response.body()
                        .getAnswer()
                        .trim();

                sendResultToActivity(question, answer);
                updateNotification("Speaking...");
                speak(answer);
            }

            @Override
            public void onFailure(
                    @NonNull Call<AiResponse> call,
                    @NonNull Throwable throwable
            ) {
                isAiRequestRunning = false;
                activeAiCall = null;

                if (call.isCanceled()) {
                    return;
                }

                handleAiError(
                        question,
                        throwable.getMessage() == null
                                ? "Unable to connect to AI server."
                                : throwable.getMessage()
                );
            }
        });
    }

    private void handleAiError(
            String question,
            String errorMessage
    ) {
        String answer =
                "Sorry darling, AI server ni connect cheyyalekapothunna.";

        android.util.Log.e("RickyyAI", errorMessage);
        sendResultToActivity(question, answer);
        updateNotification("AI connection failed");
        speak(answer);
    }

    private void speak(String text) {
        stopRecognition();

        if (textToSpeech == null
                || text == null
                || text.trim().isEmpty()) {
            scheduleRestart(900L);
            return;
        }

        isSpeaking = true;

        String utteranceId =
                "rickyy_background_" + UUID.randomUUID();

        int result = textToSpeech.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                utteranceId
        );

        if (result == TextToSpeech.ERROR) {
            isSpeaking = false;
            scheduleRestart(900L);
        }
    }

    private void recreateSpeechRecognizer(long delayMillis) {
        handler.removeCallbacks(restartRunnable);

        if (speechRecognizer != null) {
            try {
                speechRecognizer.cancel();
            } catch (Exception ignored) {
            }

            try {
                speechRecognizer.destroy();
            } catch (Exception ignored) {
            }

            speechRecognizer = null;
        }

        handler.postDelayed(() -> {
            if (isPaused || !hasMicrophonePermission()) {
                return;
            }

            initializeSpeechRecognizer();
            scheduleRestart(500L);
        }, Math.max(300L, delayMillis));
    }

    private void startListening() {
        handler.removeCallbacks(restartRunnable);

        if (isPaused
                || isSpeaking
                || isAiRequestRunning
                || isListening
                || speechRecognizer == null
                || speechIntent == null
                || !hasMicrophonePermission()) {
            return;
        }

        isListening = true;
        temporarilyMuteSystemSound();

        try {
            speechRecognizer.startListening(speechIntent);
        } catch (Exception exception) {
            isListening = false;
            restoreSystemSound();
            scheduleRestart(1400L);
        }
    }

    private void scheduleRestart(long delayMillis) {
        handler.removeCallbacks(restartRunnable);

        if (isPaused || isSpeaking || isAiRequestRunning) {
            return;
        }

        handler.postDelayed(
                restartRunnable,
                Math.max(500L, delayMillis)
        );
    }

    private void stopRecognition() {
        handler.removeCallbacks(restartRunnable);

        if (speechRecognizer != null) {
            try {
                speechRecognizer.cancel();
            } catch (Exception ignored) {
            }
        }

        isListening = false;
        restoreSystemSound();
    }

    private void temporarilyMuteSystemSound() {
        if (audioManager == null || previousSystemVolume >= 0) {
            return;
        }

        try {
            previousSystemVolume = audioManager.getStreamVolume(
                    AudioManager.STREAM_SYSTEM
            );

            audioManager.setStreamVolume(
                    AudioManager.STREAM_SYSTEM,
                    0,
                    0
            );

            handler.postDelayed(
                    this::restoreSystemSound,
                    500L
            );
        } catch (Exception ignored) {
            previousSystemVolume = -1;
        }
    }

    private void restoreSystemSoundSoon() {
        handler.postDelayed(
                this::restoreSystemSound,
                250L
        );
    }

    private void restoreSystemSound() {
        if (audioManager == null || previousSystemVolume < 0) {
            return;
        }

        try {
            audioManager.setStreamVolume(
                    AudioManager.STREAM_SYSTEM,
                    previousSystemVolume,
                    0
            );
        } catch (Exception ignored) {
        }

        previousSystemVolume = -1;
    }

    private void pauseRecognition() {
        isPaused = true;
        conversationMode = false;
        conversationEndsAt = 0L;
        waitingForQuestion = false;
        handler.removeCallbacks(conversationTimeoutRunnable);
        stopRecognition();

        if (textToSpeech != null) {
            textToSpeech.stop();
        }

        isSpeaking = false;
        updateNotification("App is handling voice");
    }

    private void sendResultToActivity(
            String question,
            String answer
    ) {
        Intent resultIntent =
                new Intent("RICKYY_VOICE_RESULT");

        resultIntent.setPackage(getPackageName());
        resultIntent.putExtra("question", question);
        resultIntent.putExtra("answer", answer);

        sendBroadcast(resultIntent);
    }

    private Notification createNotification(String message) {
        Intent openAppIntent =
                new Intent(this, MainActivity.class);

        PendingIntent pendingIntent =
                PendingIntent.getActivity(
                        this,
                        0,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        return new NotificationCompat.Builder(
                this,
                CHANNEL_ID
        )
                .setContentTitle("Baby Voice Assistant")
                .setContentText(message)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void updateNotification(String message) {
        NotificationManager manager =
                (NotificationManager) getSystemService(
                        NOTIFICATION_SERVICE
                );

        if (manager != null) {
            manager.notify(
                    NOTIFICATION_ID,
                    createNotification(message)
            );
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }

        NotificationChannel channel =
                new NotificationChannel(
                        CHANNEL_ID,
                        "Baby Voice Assistant",
                        NotificationManager.IMPORTANCE_LOW
                );

        channel.setDescription(
                "Keeps the voice assistant active"
        );
        channel.setSound(null, (AudioAttributes) null);
        channel.enableVibration(false);
        channel.setShowBadge(false);

        NotificationManager manager =
                getSystemService(NotificationManager.class);

        if (manager != null) {
            manager.createNotificationChannel(channel);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        handler.removeCallbacksAndMessages(null);
        restoreSystemSound();

        if (activeAiCall != null) {
            activeAiCall.cancel();
            activeAiCall = null;
        }

        if (timerManager != null) {
            timerManager.release();
        }

        if (stopwatchManager != null) {
            stopwatchManager.release();
        }

        if (weatherManager != null) {
            weatherManager.release();
        }

        if (newsManager != null) {
            newsManager.release();
        }

        if (translationManager != null) {
            translationManager.release();
        }

        if (currencyManager != null) {
            currencyManager.release();
        }

        if (knowledgeManager != null) {
            knowledgeManager.release();
        }

        if (speechRecognizer != null) {
            try {
                speechRecognizer.cancel();
            } catch (Exception ignored) {
            }

            speechRecognizer.destroy();
            speechRecognizer = null;
        }

        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
        }
    }
}
