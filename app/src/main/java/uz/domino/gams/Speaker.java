package uz.domino.gams;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Text to speech with a selectable voice for each language. */
class Speaker {
    private TextToSpeech tts;
    private boolean ready;
    private String pending;
    private Locale locale = Locale.US;
    private String voiceName = "";
    private float rate = 1f;

    Speaker(Context context) {
        tts = new TextToSpeech(context.getApplicationContext(), status -> {
            if (status != TextToSpeech.SUCCESS || tts == null) return;
            ready = true;
            apply();
            if (pending != null) say(pending);
            pending = null;
        });
    }

    void configure(Locale locale, String voiceName, float rate) {
        this.locale = locale;
        this.voiceName = voiceName;
        this.rate = rate;
        if (ready) apply();
    }

    private void apply() {
        tts.setSpeechRate(rate);
        tts.setLanguage(locale);
        for (Voice v : voices()) {
            if (v.getName().equals(voiceName)) tts.setVoice(v);
        }
    }

    /** Installed voices for the current language. */
    List<Voice> voices() {
        List<Voice> result = new ArrayList<>();
        if (!ready) return result;
        try {
            Set<Voice> all = tts.getVoices();
            if (all != null) {
                for (Voice v : all) {
                    if (v.getLocale().getLanguage().equals(locale.getLanguage())) result.add(v);
                }
            }
        } catch (RuntimeException ignored) {
            // Some speech engines fail to list voices.
        }
        Collections.sort(result, Comparator.comparing(Voice::getName));
        return result;
    }

    /** Stops whatever is being said and says the text. */
    void say(String text) {
        if (!ready) {
            pending = text;
            return;
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "domino");
    }

    void stop() {
        if (ready) tts.stop();
    }

    void shutdown() {
        if (tts != null) tts.shutdown();
        tts = null;
        ready = false;
    }
}
