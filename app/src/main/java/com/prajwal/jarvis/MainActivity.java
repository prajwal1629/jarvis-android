package com.prajwal.jarvis;

import android.app.Activity;
import android.os.Bundle;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.graphics.Color;
import android.util.TypedValue;
import java.util.Locale;
import java.util.ArrayList;

public class MainActivity extends Activity {

    private static final int REQUEST_MIC = 100;
    private static final int REQUEST_VOICE = 101;

    private TextView status;
    private TextView result;
    private TextToSpeech tts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(30, 30, 30, 30);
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

        result = new TextView(this);
        result.setText("I am ready. Tap the microphone and speak.");
        result.setTextSize(17);
        result.setTextColor(Color.WHITE);
        result.setGravity(Gravity.CENTER);
        result.setPadding(10, 35, 10, 35);

        Button micButton = new Button(this);
        micButton.setText("🎙 SPEAK TO JARVIS");
        micButton.setOnClickListener(v -> startVoice());

        layout.addView(title);
        layout.addView(status);
        layout.addView(result);
        layout.addView(micButton);

        setContentView(layout);

        tts = new TextToSpeech(this, code -> {
            if (code == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.getDefault());
            }
        });
    }

    private void startVoice() {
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
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        );
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to JARVIS");

        try {
            startActivityForResult(intent, REQUEST_VOICE);
        } catch (Exception e) {
            status.setText("Voice recognition unavailable");
            result.setText("Please check your Google app and speech services.");
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_MIC &&
                grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            openVoiceRecognition();
        } else if (requestCode == REQUEST_MIC) {
            status.setText("Microphone permission denied");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_VOICE && resultCode == RESULT_OK && data != null) {
            ArrayList<String> words = data.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
            );

            if (words != null && !words.isEmpty()) {
                String spoken = words.get(0);
                result.setText("You said: " + spoken);
                status.setText("JARVIS HEARD YOU");

                if (tts != null) {
                    tts.speak(
                        "You said " + spoken,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "jarvis_reply"
                    );
                }
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
