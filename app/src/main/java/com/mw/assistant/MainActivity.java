package com.mw.assistant;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import okhttp3.*;

public class MainActivity extends AppCompatActivity {

    private static final String API_KEY = BuildConfig.GEMINI_API_KEY;
    private TextView statusText;
    private Button micButton;
    private SpeechRecognizer speechRecognizer;
    private TextToSpeech tts;
    private final OkHttpClient client = new OkHttpClient();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusText = findViewById(R.id.statusText);
        micButton = findViewById(R.id.micButton);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        }

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("ur", "PK"));
            }
        });

        setupSpeechRecognizer();

        micButton.setOnClickListener(v -> {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK");
            statusText.setText("Sun raha hoon...");
            speechRecognizer.startListening(intent);
        });
    }

    private void setupSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onPartialResults(Bundle partialResults) {}
            @Override public void onEvent(int eventType, Bundle params) {}

            @Override
            public void onError(int error) {
                statusText.setText("Awaaz saaf nahi aayi, dobara try karein.");
            }

            @Override
            public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    String userSpeech = matches.get(0);
                    statusText.setText("Aap: " + userSpeech + "\n\nMW soch raha hai...");
                    askGemini(userSpeech);
                }
            }
        });
    }

    private void askGemini(String prompt) {
        try {
            JSONObject textPart = new JSONObject();
            textPart.put("text", "Tum mera personal AI assistant MW ho. Mujh se hamesha Roman Urdu mein chote aur smart jawab do. User ne kaha: " + prompt);

            JSONArray parts = new JSONArray().put(textPart);
            JSONObject content = new JSONObject().put("parts", parts);
            JSONArray contents = new JSONArray().put(content);
            JSONObject bodyJson = new JSONObject().put("contents", contents);

            String protocol = "https" + "://";
            String host = "generativelanguage." + "googleapis.com";
            String path = "/v1beta/models/gemini-2.5-flash:generateContent?key=";
            String geminiUrl = protocol + host + path + API_KEY;

            RequestBody body = RequestBody.create(bodyJson.toString(), MediaType.get("application/json; charset=utf-8"));
            Request request = new Request.Builder()
                    .url(geminiUrl)
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(() -> statusText.setText("Internet ya server error!"));
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    if (response.isSuccessful() && response.body() != null) {
                        try {
                            JSONObject jsonResponse = new JSONObject(response.body().string());
                            String reply = jsonResponse.getJSONArray("candidates")
                                    .getJSONObject(0)
                                    .getJSONObject("content")
                                    .getJSONArray("parts")
                                    .getJSONObject(0)
                                    .getString("text");

                            runOnUiThread(() -> {
                                statusText.setText("MW: " + reply);
                                tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, null);
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> statusText.setText("Jawab parhne mein masla aaya."));
                        }
                    } else {
                        runOnUiThread(() -> statusText.setText("API Error: " + response.code()));
                    }
                }
            });
        } catch (Exception e) {
            statusText.setText("Error: " + e.getMessage());
        }
    }
}
