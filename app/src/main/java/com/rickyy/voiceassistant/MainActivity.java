package com.rickyy.voiceassistant;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.rickyy.voiceassistant.models.AiRequest;
import com.rickyy.voiceassistant.models.AiResponse;

import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    private static final int MICROPHONE_PERMISSION_CODE = 101;
    private static final int NOTIFICATION_PERMISSION_CODE = 102;
    private static final long CONVERSATION_TIMEOUT_MS = 30000L;
    private static final int PHONE_ACTION_PERMISSION_CODE = 103;
    private TextView tvStatus;
    private TextView tvQuestion;
    private TextView tvAnswer;
    private TextView tvMicAnimation;
    private Button btnListen;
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
    private SpeechRecognizer speechRecognizer;
    private Intent speechIntent;
    private TextToSpeech textToSpeech;
    private AssistantCommandRouter commandRouter;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ConcurrentHashMap<String, Runnable> speechCallbacks =
            new ConcurrentHashMap<>();

    private boolean isListening = false;
    private boolean waitingForWakeWord = true;
    private boolean waitingForQuestion = false;
    private boolean isTtsReady = false;
    private boolean isActivityActive = false;
    private boolean isAiRequestRunning = false;
    private boolean conversationMode = false;
    private long conversationEndsAt = 0L;

    private final Runnable wakeRestartRunnable = this::startWakeWordListening;

    private final Runnable conversationTimeoutRunnable = () -> {
        conversationMode = false;
        conversationEndsAt = 0L;
        waitingForWakeWord = true;
        waitingForQuestion = false;

        stopCurrentListening();

        if (!isActivityActive) {
            return;
        }

        tvStatus.setText("Conversation ended");
        tvQuestion.setText("30 seconds completed");
        tvAnswer.setText("Malli \"Hey Baby\" ani piluvu");

        scheduleWakeRestart(900L);
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initializeViews();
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

        initializeTextToSpeech();
        initializeSpeechRecognizer();
        setupListenButton();

        if (hasMicrophonePermission()) {
            primeBackgroundVoiceService();
            requestNotificationPermission();
            tvStatus.setText("Rickyy AI is ready");
            tvAnswer.setText("Say \"Hey Baby\"");
        } else {
            tvStatus.setText("Microphone permission required");
            requestMicrophonePermission();
        }
    }
    private void requestPhaseOnePermissions() {
        ArrayList<String> permissions = new ArrayList<>();

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_CONTACTS
        ) != PackageManager.PERMISSION_GRANTED) {

            permissions.add(Manifest.permission.READ_CONTACTS);
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
        ) != PackageManager.PERMISSION_GRANTED) {

            permissions.add(Manifest.permission.CAMERA);
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CALL_PHONE
        ) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.CALL_PHONE);
        }

        if (android.os.Build.VERSION.SDK_INT >= 28
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ANSWER_PHONE_CALLS
        ) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.ANSWER_PHONE_CALLS);
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.SEND_SMS
        ) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.SEND_SMS);
        }

        if (android.os.Build.VERSION.SDK_INT >= 31
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
        ) != PackageManager.PERMISSION_GRANTED) {

            permissions.add(Manifest.permission.BLUETOOTH_CONNECT);
        }

        if (!permissions.isEmpty()) {
            ActivityCompat.requestPermissions(
                    this,
                    permissions.toArray(new String[0]),
                    PHONE_ACTION_PERMISSION_CODE
            );
        } else {
            requestBackgroundLaunchPermission();
        }
    }

    private void requestBackgroundLaunchPermission() {
        if (android.os.Build.VERSION.SDK_INT < 23
                || Settings.canDrawOverlays(this)) {
            return;
        }

        Toast.makeText(
                this,
                "Background lo apps open cheyadaniki 'Display over other apps' permission allow cheyyi",
                Toast.LENGTH_LONG
        ).show();

        try {
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
        } catch (Exception ignored) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
            startActivity(intent);
        }
    }
    private void initializeViews() {
        tvStatus = findViewById(R.id.tvStatus);
        tvQuestion = findViewById(R.id.tvQuestion);
        tvAnswer = findViewById(R.id.tvAnswer);
        tvMicAnimation = findViewById(R.id.tvMicAnimation);
        btnListen = findViewById(R.id.btnListen);
    }

    private void setupListenButton() {
        btnListen.setOnClickListener(view -> {
            if (!hasMicrophonePermission()) {
                requestMicrophonePermission();
                return;
            }

            cancelConversationTimeout();
            stopCurrentListening();

            beginConversationSession();
            waitingForWakeWord = false;
            waitingForQuestion = true;

            tvStatus.setText("Listening...");
            tvQuestion.setText("Cheppu Shravan...");
            tvAnswer.setText("");

            startQuestionListening();
        });
    }

    private void initializeTextToSpeech() {
        textToSpeech = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS) {
                isTtsReady = false;
                return;
            }

            int result = textToSpeech.setLanguage(new Locale("en", "IN"));

            if (result == TextToSpeech.LANG_MISSING_DATA
                    || result == TextToSpeech.LANG_NOT_SUPPORTED) {

                isTtsReady = false;
                Toast.makeText(
                        this,
                        "Text to speech language unavailable",
                        Toast.LENGTH_LONG
                ).show();
                return;
            }

            isTtsReady = true;
            textToSpeech.setSpeechRate(1.02f);
            textToSpeech.setPitch(1.0f);

            textToSpeech.setOnUtteranceProgressListener(
                    new UtteranceProgressListener() {
                        @Override
                        public void onStart(String utteranceId) {
                        }

                        @Override
                        public void onDone(String utteranceId) {
                            runSpeechCallback(utteranceId);
                        }

                        @Override
                        public void onError(String utteranceId) {
                            runSpeechCallback(utteranceId);
                        }
                    }
            );
        });
    }

    private void runSpeechCallback(String utteranceId) {
        Runnable callback = speechCallbacks.remove(utteranceId);

        if (callback == null) {
            return;
        }

        runOnUiThread(callback);
    }

    private void initializeSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(
                    this,
                    "Speech recognition unavailable",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);

        speechIntent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        );

        speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN");
        speechIntent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                "en-IN"
        );

        speechIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        speechIntent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        speechIntent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);

        speechIntent.putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
                400L
        );

        speechIntent.putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                650L
        );

        speechIntent.putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                450L
        );

        speechRecognizer.setRecognitionListener(
                new RecognitionListener() {

                    @Override
                    public void onReadyForSpeech(Bundle params) {
                        tvMicAnimation.setText("🎙️");

                        if (waitingForWakeWord) {
                            updateStatus("Say \"Hey Baby\"");
                            tvQuestion.setText("Listening for wake word...");
                        } else {
                            updateStatus("Listening...");
                            tvQuestion.setText("Cheppu Shravan...");
                        }
                    }

                    @Override
                    public void onBeginningOfSpeech() {
                        tvMicAnimation.setText("🟢");
                    }

                    @Override
                    public void onRmsChanged(float rmsdB) {
                        tvMicAnimation.setText(rmsdB > 4 ? "🟢" : "🎙️");
                    }

                    @Override
                    public void onBufferReceived(byte[] buffer) {
                    }

                    @Override
                    public void onEndOfSpeech() {
                        isListening = false;
                        tvMicAnimation.setText("🎙️");
                        updateStatus("Processing...");
                    }

                    @Override
                    public void onError(int error) {
                        isListening = false;
                        tvMicAnimation.setText("🎙️");

                        if (!isActivityActive || isAiRequestRunning) {
                            return;
                        }

                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            updateStatus("Microphone permission required");
                            return;
                        }

                        long retryDelay;

                        if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                            retryDelay = 1200L;
                        } else if (error == SpeechRecognizer.ERROR_NO_MATCH
                                || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            retryDelay = waitingForQuestion ? 650L : 1400L;
                        } else {
                            retryDelay = 1000L;
                        }

                        restartCurrentModeWithDelay(retryDelay);
                    }

                    @Override
                    public void onResults(Bundle results) {
                        isListening = false;
                        tvMicAnimation.setText("🎙️");

                        ArrayList<String> matches =
                                results.getStringArrayList(
                                        SpeechRecognizer.RESULTS_RECOGNITION
                                );

                        if (matches == null || matches.isEmpty()) {
                            restartCurrentModeWithDelay(900L);
                            return;
                        }

                        String recognizedText = matches.get(0).trim();

                        if (recognizedText.isEmpty()) {
                            restartCurrentModeWithDelay(900L);
                            return;
                        }

                        tvQuestion.setText(recognizedText);

                        if (waitingForWakeWord) {
                            checkWakeWord(recognizedText);
                            return;
                        }

                        if (waitingForQuestion) {
                            waitingForQuestion = false;
                            cancelConversationTimeout();
                            processQuestion(recognizedText);
                            return;
                        }

                        restartWakeWordListening();
                    }

                    @Override
                    public void onPartialResults(Bundle partialResults) {
                    }

                    @Override
                    public void onEvent(int eventType, Bundle params) {
                    }
                }
        );
    }

    private void checkWakeWord(String text) {
        String normalized = text.toLowerCase(Locale.ROOT).trim();

        if (!containsWakeWord(normalized)) {
            restartWakeWordListening();
            return;
        }

        beginConversationSession();
        waitingForWakeWord = false;
        waitingForQuestion = false;
        tvQuestion.setText("Hey Baby");

        speakText(
                "Yes darling, cheppu",
                this::startQuestionListening
        );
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
        String cleanQuestion = question == null ? "" : question.trim();

        if (cleanQuestion.isEmpty()) {
            speakText(
                    "Naku question vinapadaledhu. Malli cheppu.",
                    this::startQuestionListening
            );
            return;
        }

        updateStatus("Thinking...");
        tvQuestion.setText(cleanQuestion);

        String normalized = cleanQuestion.toLowerCase(Locale.ROOT);


        if (handlePhaseTwoACommand(cleanQuestion, normalized)) {
            return;
        }

        if (normalized.contains("your name")
                || normalized.contains("nee peru")
                || normalized.contains("what is your name")) {

            showAndSpeakLocalAnswer(
                    "My name is Baby. I am your personal voice assistant."
            );
            return;
        }

        if (normalized.contains("how are you")
                || normalized.contains("ela unnav")
                || normalized.contains("yela unnav")) {

            showAndSpeakLocalAnswer(
                    "I am doing great darling. Nuvvu ela unnav?"
            );
            return;
        }

        if (normalized.equals("hello")
                || normalized.equals("hi")
                || normalized.equals("hey")) {

            showAndSpeakLocalAnswer(
                    "Hello darling. How can I help you?"
            );
            return;
        }

        if (handleOnlineCommand(cleanQuestion, normalized)) {
            return;
        }

        AssistantCommandRouter.CommandResult commandResult =
                commandRouter.resolveCommand(cleanQuestion);

        if (commandResult != null) {
            handlePhoneCommand(commandResult);
            return;
        }

        askRickyyAI(cleanQuestion);
    }


    private boolean handlePhaseTwoACommand(
            String originalQuestion,
            String normalized
    ) {
        if (calculatorManager != null
                && calculatorManager.isCalculatorCommand(normalized)) {

            showAndSpeakLocalAnswer(
                    calculatorManager.calculate(originalQuestion)
            );
            return true;
        }

        if (timerManager != null
                && timerManager.isTimerCommand(normalized)) {

            showAndSpeakLocalAnswer(
                    timerManager.handleTimerCommand(originalQuestion)
            );
            return true;
        }

        if (stopwatchManager != null
                && stopwatchManager.isStopwatchCommand(normalized)) {

            showAndSpeakLocalAnswer(
                    stopwatchManager.handleStopwatchCommand(originalQuestion)
            );
            return true;
        }

        if (notesManager != null
                && notesManager.isNotesCommand(normalized)) {

            showAndSpeakLocalAnswer(
                    notesManager.handleCommand(originalQuestion)
            );
            return true;
        }

        if (memoryManager != null
                && memoryManager.isMemoryCommand(normalized)) {

            showAndSpeakLocalAnswer(
                    memoryManager.handleCommand(originalQuestion)
            );
            return true;
        }

        if (reminderManager != null
                && reminderManager.isReminderCommand(normalized)) {

            showAndSpeakLocalAnswer(
                    reminderManager.handleCommand(originalQuestion)
            );
            return true;
        }

        return false;
    }

    private boolean handleOnlineCommand(
            String originalQuestion,
            String normalized
    ) {
        OnlineResultCallback standardCallback =
                createOnlineCallback(originalQuestion, false);

        if (weatherManager != null
                && weatherManager.isWeatherCommand(normalized)) {
            updateStatus("Checking weather...");
            tvAnswer.setText("Getting latest weather...");
            weatherManager.handleCommand(originalQuestion, standardCallback);
            return true;
        }

        if (newsManager != null
                && newsManager.isNewsCommand(normalized)) {
            updateStatus("Getting news...");
            tvAnswer.setText("Fetching latest headlines...");
            newsManager.handleCommand(originalQuestion, standardCallback);
            return true;
        }

        if (translationManager != null
                && translationManager.isTranslationCommand(normalized)) {
            updateStatus("Translating...");
            tvAnswer.setText("Translating your text...");
            translationManager.handleCommand(originalQuestion, standardCallback);
            return true;
        }

        if (currencyManager != null
                && currencyManager.isCurrencyCommand(normalized)) {
            updateStatus("Converting currency...");
            tvAnswer.setText("Getting exchange rate...");
            currencyManager.handleCommand(originalQuestion, standardCallback);
            return true;
        }

        if (knowledgeManager != null
                && knowledgeManager.isKnowledgeCommand(normalized)) {
            updateStatus("Searching knowledge...");
            tvAnswer.setText("Checking a quick knowledge source...");
            knowledgeManager.handleCommand(
                    originalQuestion,
                    createOnlineCallback(originalQuestion, true)
            );
            return true;
        }

        return false;
    }

    private OnlineResultCallback createOnlineCallback(
            String originalQuestion,
            boolean fallbackToAi
    ) {
        return new OnlineResultCallback() {
            @Override
            public void onSuccess(String answer) {
                runOnUiThread(() -> {
                    if (!isActivityActive) {
                        return;
                    }
                    showAndSpeakLocalAnswer(answer);
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    if (!isActivityActive) {
                        return;
                    }

                    if (fallbackToAi) {
                        askRickyyAI(originalQuestion);
                    } else {
                        showAndSpeakLocalAnswer(message);
                    }
                });
            }
        };
    }

    private void handlePhoneCommand(
            AssistantCommandRouter.CommandResult commandResult
    ) {
        stopCurrentListening();
        cancelConversationTimeout();

        String successMessage = commandResult.getSuccessMessage();

        tvAnswer.setText(successMessage);
        updateStatus(successMessage);

        speakText(successMessage, () -> {
            boolean opened = commandResult.execute();

            if (!opened && isActivityActive) {
                String failureMessage = commandResult.getFailureMessage();
                tvAnswer.setText(failureMessage);
                updateStatus(failureMessage);

                speakText(
                        failureMessage,
                        this::startQuestionListening
                );
            }
        });
    }

    private void showAndSpeakLocalAnswer(String answer) {
        tvAnswer.setText(answer);
        speakText(answer, this::startQuestionListening);
    }

    private void askRickyyAI(String question) {
        if (isAiRequestRunning) {
            return;
        }

        stopCurrentListening();
        cancelConversationTimeout();

        isAiRequestRunning = true;
        waitingForWakeWord = false;
        waitingForQuestion = false;

        updateStatus("Thinking...");
        tvAnswer.setText("Rickyy AI is thinking...");

        AiRequest request = new AiRequest(question);

        AiApiClient.getApiService()
                .askAssistant(request)
                .enqueue(new Callback<AiResponse>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<AiResponse> call,
                            @NonNull Response<AiResponse> response
                    ) {
                        isAiRequestRunning = false;

                        if (!isActivityActive) {
                            return;
                        }

                        if (!response.isSuccessful()) {
                            speakErrorAndContinue(
                                    "Server error. Code: " + response.code()
                            );
                            return;
                        }

                        AiResponse aiResponse = response.body();

                        if (aiResponse == null
                                || aiResponse.getAnswer() == null
                                || aiResponse.getAnswer().trim().isEmpty()) {

                            speakErrorAndContinue(
                                    "AI response empty ga vachindi."
                            );
                            return;
                        }

                        String answer = aiResponse.getAnswer().trim();

                        tvAnswer.setText(answer);
                        updateStatus("Speaking...");

                        speakText(
                                answer,
                                MainActivity.this::startQuestionListening
                        );
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<AiResponse> call,
                            @NonNull Throwable throwable
                    ) {
                        isAiRequestRunning = false;

                        if (!isActivityActive) {
                            return;
                        }

                        speakErrorAndContinue(
                                "Backend ki connect avvalekapothunna. "
                                        + "Server mariyu Wi-Fi check cheyyi."
                        );
                    }
                });
    }

    private void speakErrorAndContinue(String message) {
        updateStatus("Error");
        tvAnswer.setText(message);
        speakText(message, this::startQuestionListening);
    }

    private void speakText(String text, Runnable afterSpeaking) {
        stopCurrentListening();

        if (text == null || text.trim().isEmpty()) {
            if (afterSpeaking != null) {
                afterSpeaking.run();
            }
            return;
        }

        updateStatus("Speaking...");

        if (!isTtsReady || textToSpeech == null) {
            if (afterSpeaking != null) {
                afterSpeaking.run();
            }
            return;
        }

        String utteranceId = "rickyy_" + UUID.randomUUID();

        if (afterSpeaking != null) {
            speechCallbacks.put(utteranceId, afterSpeaking);
        }

        textToSpeech.stop();

        int result = textToSpeech.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                utteranceId
        );

        if (result == TextToSpeech.ERROR) {
            Runnable callback = speechCallbacks.remove(utteranceId);

            if (callback != null) {
                callback.run();
            }
        }
    }

    private void startWakeWordListening() {
        if (!canStartRecognition()) {
            return;
        }

        cancelConversationTimeout();

        conversationMode = false;
        waitingForWakeWord = true;
        waitingForQuestion = false;

        updateStatus("Say \"Hey Baby\"");
        tvAnswer.setText("Baby is waiting for your voice...");
        tvQuestion.setText("Listening for wake word...");

        startListening();
    }

    private void startQuestionListening() {
        if (!canStartRecognition()) {
            return;
        }

        conversationMode = true;
        waitingForWakeWord = false;
        waitingForQuestion = true;

        updateStatus("Listening...");
        tvQuestion.setText("Cheppu Shravan...");
        tvAnswer.setText("");

        if (!hasConversationTimeRemaining()) {
            conversationTimeoutRunnable.run();
            return;
        }

        startListening();
        scheduleConversationTimeoutForRemainingTime();
    }

    private boolean canStartRecognition() {
        return isActivityActive
                && hasMicrophonePermission()
                && speechRecognizer != null
                && speechIntent != null
                && !isAiRequestRunning;
    }

    private void startListening() {
        if (!canStartRecognition() || isListening) {
            return;
        }

        isListening = true;

        mainHandler.postDelayed(() -> {
            if (!canStartRecognition()) {
                isListening = false;
                return;
            }

            try {
                speechRecognizer.startListening(speechIntent);
            } catch (Exception exception) {
                isListening = false;
                restartCurrentModeWithDelay(1000L);
            }
        }, 250L);
    }

    private void stopCurrentListening() {
        mainHandler.removeCallbacks(wakeRestartRunnable);

        if (speechRecognizer != null) {
            try {
                speechRecognizer.cancel();
            } catch (Exception ignored) {
            }
        }

        isListening = false;
    }

    private void restartCurrentModeWithDelay(long delayMillis) {
        if (!isActivityActive || isAiRequestRunning) {
            return;
        }

        mainHandler.removeCallbacks(wakeRestartRunnable);

        mainHandler.postDelayed(() -> {
            if (!isActivityActive || isAiRequestRunning) {
                return;
            }

            if (conversationMode) {
                if (hasConversationTimeRemaining()) {
                    startQuestionListening();
                } else {
                    conversationTimeoutRunnable.run();
                }
            } else {
                startWakeWordListening();
            }
        }, delayMillis);
    }

    private void restartWakeWordListening() {
        conversationMode = false;
        conversationEndsAt = 0L;
        waitingForWakeWord = true;
        waitingForQuestion = false;

        cancelConversationTimeout();

        if (!isActivityActive || isAiRequestRunning) {
            return;
        }

        scheduleWakeRestart(1200L);
    }

    private void scheduleWakeRestart(long delayMillis) {
        mainHandler.removeCallbacks(wakeRestartRunnable);
        mainHandler.postDelayed(
                wakeRestartRunnable,
                Math.max(500L, delayMillis)
        );
    }

    private void beginConversationSession() {
        conversationMode = true;
        conversationEndsAt =
                android.os.SystemClock.elapsedRealtime()
                        + CONVERSATION_TIMEOUT_MS;

        scheduleConversationTimeoutForRemainingTime();
    }

    private boolean hasConversationTimeRemaining() {
        return conversationMode
                && conversationEndsAt > 0L
                && android.os.SystemClock.elapsedRealtime()
                < conversationEndsAt;
    }

    private void scheduleConversationTimeoutForRemainingTime() {
        cancelConversationTimeout();

        if (!conversationMode || conversationEndsAt <= 0L) {
            return;
        }

        long remaining =
                conversationEndsAt
                        - android.os.SystemClock.elapsedRealtime();

        if (remaining <= 0L) {
            conversationTimeoutRunnable.run();
            return;
        }

        mainHandler.postDelayed(
                conversationTimeoutRunnable,
                remaining
        );
    }

    private void startConversationTimeout() {
        scheduleConversationTimeoutForRemainingTime();
    }

    private void cancelConversationTimeout() {
        mainHandler.removeCallbacks(conversationTimeoutRunnable);
    }

    private void updateStatus(String status) {
        runOnUiThread(() -> tvStatus.setText(status));
    }

    private void requestNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    NOTIFICATION_PERMISSION_CODE
            );
            return;
        }

        requestPhaseOnePermissions();
    }

    private void primeBackgroundVoiceService() {
        Intent serviceIntent =
                new Intent(this, VoiceForegroundService.class);
        serviceIntent.setAction(
                VoiceForegroundService.ACTION_PAUSE_LISTENING
        );

        try {
            if (android.os.Build.VERSION.SDK_INT
                    >= android.os.Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(
                        this,
                        serviceIntent
                );
            } else {
                startService(serviceIntent);
            }
        } catch (Exception exception) {
            Toast.makeText(
                    this,
                    "Background voice service start avvaledhu: "
                            + exception.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void startVoiceService() {
        Intent serviceIntent =
                new Intent(this, VoiceForegroundService.class);

        try {
            if (android.os.Build.VERSION.SDK_INT
                    >= android.os.Build.VERSION_CODES.O) {

                ContextCompat.startForegroundService(
                        this,
                        serviceIntent
                );

            } else {
                startService(serviceIntent);
            }

        } catch (Exception exception) {
            Toast.makeText(
                    this,
                    "Voice service start avvaledhu: "
                            + exception.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void pauseBackgroundVoiceService() {
        Intent intent = new Intent(this, VoiceForegroundService.class);
        intent.setAction(VoiceForegroundService.ACTION_PAUSE_LISTENING);
        startService(intent);
    }

    private void resumeBackgroundVoiceService() {
        if (!hasMicrophonePermission()) {
            return;
        }

        Intent intent = new Intent(this, VoiceForegroundService.class);
        intent.setAction(VoiceForegroundService.ACTION_RESUME_LISTENING);

        if (android.os.Build.VERSION.SDK_INT
                >= android.os.Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(this, intent);
        } else {
            startService(intent);
        }
    }

    private boolean hasMicrophonePermission() {
        return ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestMicrophonePermission() {
        ActivityCompat.requestPermissions(
                this,
                new String[]{Manifest.permission.RECORD_AUDIO},
                MICROPHONE_PERMISSION_CODE
        );
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults
    ) {
        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode == MICROPHONE_PERMISSION_CODE) {

            if (grantResults.length > 0
                    && grantResults[0]
                    == PackageManager.PERMISSION_GRANTED) {

                primeBackgroundVoiceService();
                requestNotificationPermission();
                restartWakeWordListening();

            } else {
                updateStatus("Microphone permission required");

                Toast.makeText(
                        this,
                        "Rickyy AI work avvadaniki "
                                + "microphone permission kavali",
                        Toast.LENGTH_LONG
                ).show();
            }

            return;
        }

        if (requestCode == NOTIFICATION_PERMISSION_CODE) {
            requestPhaseOnePermissions();
            return;
        }

        if (requestCode == PHONE_ACTION_PERMISSION_CODE) {

            boolean contactsGranted =
                    ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.READ_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED;

            boolean cameraGranted =
                    ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED;

            boolean callGranted =
                    ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.CALL_PHONE
                    ) == PackageManager.PERMISSION_GRANTED;

            boolean smsGranted =
                    ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.SEND_SMS
                    ) == PackageManager.PERMISSION_GRANTED;

            if (!contactsGranted || !cameraGranted
                    || !callGranted || !smsGranted) {
                Toast.makeText(
                        this,
                        "Contacts, calls, SMS and flashlight commands kosam permissions allow cheyyi",
                        Toast.LENGTH_LONG
                ).show();
            }

            requestBackgroundLaunchPermission();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        isActivityActive = true;

        if (hasMicrophonePermission()) {
            pauseBackgroundVoiceService();
        }

        if (hasMicrophonePermission()
                && speechRecognizer != null
                && !isAiRequestRunning) {

            restartWakeWordListening();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();

        isActivityActive = false;
        cancelConversationTimeout();
        stopCurrentListening();
        resumeBackgroundVoiceService();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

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

        isActivityActive = false;
        cancelConversationTimeout();
        isAiRequestRunning = false;

        mainHandler.removeCallbacksAndMessages(null);
        stopCurrentListening();
        speechCallbacks.clear();

        if (speechRecognizer != null) {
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
