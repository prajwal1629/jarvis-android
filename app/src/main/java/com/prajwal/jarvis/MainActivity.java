
package com.prajwal.jarvis;

import android.app.Activity;
import android.os.Bundle;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.text.InputType;
import android.graphics.Color;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.widget.EditText;

import org.json.JSONObject;
import org.json.JSONArray;

import java.net.HttpURLConnection;
import java.net.URL;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Locale;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQUEST_MIC = 100;
    private static final int REQUEST_VOICE = 101;
    private static final int REQUEST_WAKE_SERVICE = 102;

    private static final String WORKER_URL =
        "https://jarvis-gemini.prajwalx1629.workers.dev";

    private TextView status;
    private TextView result;
    private EditText tokenInput;
    private TextToSpeech tts;

    private final ExecutorService executor =
        Executors.newSingleThreadExecutor();

    private final ArrayList<JSONObject> conversationHistory =
        new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(25, 25, 25, 25);
        layout.setBackgroundColor(Color.rgb(10, 15, 30));

        TextView title = new TextView(this);
        title.setText("J.A.R.V.I.S");
        title.setTextSize(34);
        title.setTextColor(Color.CYAN);
        title.setGravity(Gravity.CENTER);

        status = new TextView(this);
        status.setText("SYSTEM ONLINE");
        status.setTextSize(18);
        status.setTextColor(Color.WHITE);
        status.setGravity(Gravity.CENTER);

        tokenInput = new EditText(this);
        tokenInput.setHint("Enter your private access token");
        tokenInput.setTextColor(Color.WHITE);
        tokenInput.setHintTextColor(Color.GRAY);
        tokenInput.setSingleLine(true);
        tokenInput.setInputType(
            InputType.TYPE_CLASS_TEXT |
            InputType.TYPE_TEXT_VARIATION_PASSWORD
        );

        result = new TextView(this);
        result.setText("I am ready. Enter your token and speak.");
        result.setTextSize(17);
        result.setTextColor(Color.WHITE);
        result.setGravity(Gravity.CENTER);
        result.setPadding(10, 25, 10, 25);

        Button micButton = new Button(this);
        micButton.setText("SPEAK TO JARVIS");
        micButton.setOnClickListener(v -> startVoice());

        Button serviceButton = new Button(this);
        serviceButton.setText("START BACKGROUND SERVICE");
        serviceButton.setOnClickListener(v -> startBackgroundService());

        layout.addView(title);
        layout.addView(status);
        layout.addView(tokenInput);
        layout.addView(result);
        layout.addView(micButton);
        layout.addView(serviceButton);

        setContentView(layout);

        tts = new TextToSpeech(this, code -> {
            if (code == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.getDefault());
            }
        });
    }

    private void startBackgroundService() {

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO},
                REQUEST_WAKE_SERVICE
            );
            return;
        }

        launchBackgroundService();
    }

    private void launchBackgroundService() {
        try {
            Intent serviceIntent =
                new Intent(this, WakeWordService.class);

            startForegroundService(serviceIntent);

            status.setText("BACKGROUND SERVICE STARTED");
            result.setText(
                "JARVIS background service is running."
            );

        } catch (Exception e) {
            status.setText("SERVICE START FAILED");
            result.setText(e.getClass().getSimpleName()
                + ": " + e.getMessage());
        }
    }

    private void startVoice() {
        if (tokenInput.getText().toString().trim().isEmpty()) {
            status.setText("Enter your access token first");
            return;
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO},
                REQUEST_MIC
            );
            return;
        }

        openVoiceRecognition();
    }

    private void openVoiceRecognition() {
        Intent intent = new Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        );

        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        );

        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE,
            Locale.getDefault()
        );

        intent.putExtra(
            RecognizerIntent.EXTRA_PROMPT,
            "Speak to JARVIS"
        );

        try {
            startActivityForResult(intent, REQUEST_VOICE);
        } catch (Exception e) {
            status.setText("Voice recognition unavailable");
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {

        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        );

        if (grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {

            if (requestCode == REQUEST_MIC) {
                openVoiceRecognition();
            } else if (requestCode == REQUEST_WAKE_SERVICE) {
                launchBackgroundService();
            }

        } else {
            status.setText("Microphone permission denied");
        }
    }

    @Override
    protected void onActivityResult(
            int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_VOICE &&
                resultCode == RESULT_OK && data != null) {

            ArrayList<String> words = data.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
            );

            if (words != null && !words.isEmpty()) {
                String spoken = words.get(0);

                result.setText("You said: " + spoken);
                status.setText("JARVIS THINKING...");

                askGemini(spoken);
            }
        }
    }

    private void askGemini(String message) {
        String token = tokenInput.getText().toString().trim();

        ((InputMethodManager) getSystemService(
            Context.INPUT_METHOD_SERVICE
        )).hideSoftInputFromWindow(
            tokenInput.getWindowToken(), 0
        );

        tokenInput.clearFocus();

        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                URL url = new URL(WORKER_URL);
                connection = (HttpURLConnection) url.openConnection();

                connection.setRequestMethod("POST");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(90000);
                connection.setDoOutput(true);

                connection.setRequestProperty(
                    "Content-Type", "application/json"
                );

                connection.setRequestProperty(
                    "Authorization", "Bearer " + token
                );

                JSONObject body = new JSONObject();
                body.put("message", message);

                JSONArray historyJson = new JSONArray();

                for (JSONObject item : conversationHistory) {
                    historyJson.put(item);
                }

                body.put("history", historyJson);

                byte[] payload = body.toString().getBytes("UTF-8");

                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload);
                }

                int responseCode = connection.getResponseCode();

                InputStream stream = responseCode >= 200 &&
                    responseCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();

                StringBuilder responseText = new StringBuilder();

                try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, "UTF-8"))) {

                    String line;

                    while ((line = reader.readLine()) != null) {
                        responseText.append(line);
                    }
                }

                JSONObject json = new JSONObject(
                    responseText.toString()
                );

                if (responseCode >= 200 && responseCode < 300) {
                    String reply = json.optString(
                        "reply", "I could not generate an answer."
                    );

                    JSONObject userMessage = new JSONObject();
                    userMessage.put("role", "user");
                    userMessage.put("text", message);

                    JSONObject assistantMessage = new JSONObject();
                    assistantMessage.put("role", "model");
                    assistantMessage.put("text", reply);

                    conversationHistory.add(userMessage);
                    conversationHistory.add(assistantMessage);

                    while (conversationHistory.size() > 12) {
                        conversationHistory.remove(0);
                    }

                    runOnUiThread(() -> {
                        status.setText("JARVIS ONLINE");
                        result.setText("JARVIS: " + reply);

                        if (tts != null) {
                            tts.speak(
                                reply,
                                TextToSpeech.QUEUE_FLUSH,
                                null,
                                "jarvis_reply"
                            );
                        }
                    });

                } else {
                    String error = json.optString(
                        "error", "Request failed"
                    );

                    runOnUiThread(() -> {
                        status.setText("CONNECTION ERROR");
                        result.setText("Error: " + error);
                    });
                }

            } catch (Exception e) {
                String errorMessage =
                    e.getClass().getSimpleName()
                    + ": " + e.getMessage();

                runOnUiThread(() -> {
                    status.setText("REQUEST FAILED");
                    result.setText(errorMessage);
                });

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();

        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }

        super.onDestroy();
    }
}
