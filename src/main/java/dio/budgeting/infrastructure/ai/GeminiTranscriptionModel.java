package dio.budgeting.infrastructure.ai;

import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import org.springframework.ai.audio.transcription.AudioTranscription;
import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.audio.transcription.AudioTranscriptionResponse;
import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Map;

/**
 * Speech-to-text backed by Gemini: the audio is sent inline to a multimodal Gemini model
 * with an instruction to return only the verbatim transcription.
 * Spring AI has no Gemini TranscriptionModel, so this adapts the Gemini SDK to that interface.
 */
@Component
public class GeminiTranscriptionModel implements TranscriptionModel {

    private static final String INSTRUCTION = """
            Transcribe this audio verbatim, in the language it was spoken.
            Return only the transcription text, with no comments, labels or timestamps.
            If there is no intelligible speech, return an empty response.
            """;

    private static final Map<String, String> MIME_BY_EXTENSION = Map.of(
            "mp3", "audio/mp3",
            "wav", "audio/wav",
            "ogg", "audio/ogg",
            "flac", "audio/flac",
            "aac", "audio/aac",
            "aiff", "audio/aiff",
            "m4a", "audio/mp4",
            "mp4", "audio/mp4",
            "webm", "audio/webm");

    private final Client client;
    private final String model;

    public GeminiTranscriptionModel(Client client,
                                    @Value("${app.gemini.transcription.model:gemini-2.5-flash}") String model) {
        this.client = client;
        this.model = model;
    }

    @Override
    public AudioTranscriptionResponse call(AudioTranscriptionPrompt prompt) {
        Resource audio = prompt.getInstructions();
        Content content = Content.fromParts(
                Part.fromText(INSTRUCTION),
                Part.fromBytes(readBytes(audio), mimeType(audio.getFilename())));
        GenerateContentConfig config = GenerateContentConfig.builder().temperature(0f).build();

        GenerateContentResponse response = client.models.generateContent(model, content, config);
        String text = response.text();
        return new AudioTranscriptionResponse(new AudioTranscription(text == null ? "" : text.trim()));
    }

    static String mimeType(String filename) {
        if (filename != null && filename.contains(".")) {
            String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
            String mime = MIME_BY_EXTENSION.get(extension);
            if (mime != null) {
                return mime;
            }
        }
        return "audio/mp3";
    }

    private static byte[] readBytes(Resource audio) {
        try {
            return audio.getContentAsByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the audio file", e);
        }
    }
}
