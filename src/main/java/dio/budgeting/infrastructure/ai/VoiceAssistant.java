package dio.budgeting.infrastructure.ai;

import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * Integration glue for the voice flow: speech-to-text, tool calling and text-to-speech.
 * Business rules stay in the use cases, which the model reaches only through tools.
 */
@Service
public class VoiceAssistant {

    private final TranscriptionModel transcriptionModel;
    private final ChatClient chatClient;
    private final TextToSpeechModel textToSpeechModel;

    public VoiceAssistant(TranscriptionModel transcriptionModel, ChatClient chatClient,
                          TextToSpeechModel textToSpeechModel) {
        this.transcriptionModel = transcriptionModel;
        this.chatClient = chatClient;
        this.textToSpeechModel = textToSpeechModel;
    }

    /** Full flow: audio in, MP3 out. */
    public VoiceReply handle(Resource audio) {
        String transcription = transcribe(audio);
        String answer = ask(transcription);
        return new VoiceReply(transcription, answer, speak(answer));
    }

    public String transcribe(Resource audio) {
        String text = transcriptionModel.transcribe(audio);
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("No speech could be recognized in the audio");
        }
        return text.trim();
    }

    public String ask(String text) {
        return chatClient.prompt()
                .system(s -> s.param("today", LocalDate.now().toString()))
                .user(text)
                .call()
                .content();
    }

    public byte[] speak(String text) {
        return textToSpeechModel.call(text);
    }

    public record VoiceReply(String transcription, String answer, byte[] audio) {
    }
}
