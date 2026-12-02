package dio.budgeting.infrastructure.ai;

import com.google.genai.Client;
import com.google.genai.types.Blob;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import com.google.genai.types.PrebuiltVoiceConfig;
import com.google.genai.types.SpeechConfig;
import com.google.genai.types.VoiceConfig;
import org.springframework.ai.audio.tts.Speech;
import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.audio.tts.TextToSpeechResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Text-to-speech backed by a Gemini TTS model. Gemini returns raw 16-bit PCM (mono, 24 kHz by default),
 * which is wrapped in a WAV header so clients can play it directly.
 * Spring AI has no Gemini TextToSpeechModel, so this adapts the Gemini SDK to that interface.
 */
@Component
public class GeminiTextToSpeechModel implements TextToSpeechModel {

    private static final Pattern RATE = Pattern.compile("rate=(\\d+)");
    private static final int DEFAULT_SAMPLE_RATE = 24_000;

    private final Client client;
    private final String model;
    private final String voice;

    public GeminiTextToSpeechModel(Client client,
                                   @Value("${app.gemini.speech.model:gemini-2.5-flash-preview-tts}") String model,
                                   @Value("${app.gemini.speech.voice:Kore}") String voice) {
        this.client = client;
        this.model = model;
        this.voice = voice;
    }

    @Override
    public TextToSpeechResponse call(TextToSpeechPrompt prompt) {
        GenerateContentConfig config = GenerateContentConfig.builder()
                .responseModalities("AUDIO")
                .speechConfig(SpeechConfig.builder()
                        .voiceConfig(VoiceConfig.builder()
                                .prebuiltVoiceConfig(PrebuiltVoiceConfig.builder().voiceName(voice))))
                .build();

        GenerateContentResponse response =
                client.models.generateContent(model, prompt.getInstructions().getText(), config);

        Blob audio = response.parts() == null ? null : response.parts().stream()
                .map(Part::inlineData)
                .flatMap(java.util.Optional::stream)
                .filter(blob -> blob.data().isPresent())
                .findFirst()
                .orElse(null);
        if (audio == null) {
            throw new IllegalStateException("Gemini returned no audio for the text-to-speech request");
        }
        byte[] pcm = audio.data().get();
        int sampleRate = sampleRate(audio.mimeType().orElse(""));
        return new TextToSpeechResponse(List.of(new Speech(toWav(pcm, sampleRate))));
    }

    @Override
    public Flux<TextToSpeechResponse> stream(TextToSpeechPrompt prompt) {
        return Flux.just(call(prompt));
    }

    static int sampleRate(String mimeType) {
        Matcher matcher = RATE.matcher(mimeType);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : DEFAULT_SAMPLE_RATE;
    }

    /** Wraps 16-bit little-endian mono PCM in a RIFF/WAV container. */
    static byte[] toWav(byte[] pcm, int sampleRate) {
        int channels = 1;
        int bitsPerSample = 16;
        int byteRate = sampleRate * channels * bitsPerSample / 8;
        ByteBuffer header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        header.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVE".getBytes());
        header.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) channels)
                .putInt(sampleRate).putInt(byteRate).putShort((short) (channels * bitsPerSample / 8))
                .putShort((short) bitsPerSample);
        header.put("data".getBytes()).putInt(pcm.length);

        ByteArrayOutputStream wav = new ByteArrayOutputStream(44 + pcm.length);
        wav.writeBytes(header.array());
        wav.writeBytes(pcm);
        return wav.toByteArray();
    }
}
