package dio.budgeting.infrastructure.web;

import dio.budgeting.infrastructure.ai.VoiceAssistant;
import dio.budgeting.infrastructure.ai.VoiceAssistant.VoiceReply;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/ai")
public class AiController {

    static final MediaType AUDIO_MPEG = MediaType.parseMediaType("audio/mpeg");

    private final VoiceAssistant assistant;

    public AiController(VoiceAssistant assistant) {
        this.assistant = assistant;
    }

    /**
     * Voice command endpoint: receives an audio file and returns the spoken answer as MP3.
     * The transcription and text answer are also returned (URL-encoded) in response headers.
     */
    @PostMapping(value = "/voice", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = "audio/mpeg")
    public ResponseEntity<byte[]> voice(@RequestParam("audio") MultipartFile audio) throws IOException {
        if (audio.isEmpty()) {
            throw new IllegalArgumentException("Audio file is empty");
        }
        VoiceReply reply = assistant.handle(toResource(audio));
        return ResponseEntity.ok()
                .contentType(AUDIO_MPEG)
                .header("Content-Disposition", "inline; filename=\"answer.mp3\"")
                .header("X-Transcription", encode(reply.transcription()))
                .header("X-Answer", encode(reply.answer()))
                .body(reply.audio());
    }

    /** Text endpoint for testing the tool-calling flow without audio. */
    @PostMapping("/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        return new ChatResponse(assistant.ask(request.message()));
    }

    /** Converts a text into MP3 speech. */
    @PostMapping(value = "/speech", produces = "audio/mpeg")
    public ResponseEntity<byte[]> speech(@Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok().contentType(AUDIO_MPEG).body(assistant.speak(request.message()));
    }

    private static ByteArrayResource toResource(MultipartFile file) throws IOException {
        // The transcription API infers the audio format from the file name, so it must be preserved.
        String filename = file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()
                ? "audio.mp3" : file.getOriginalFilename();
        return new ByteArrayResource(file.getBytes()) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    public record ChatRequest(@NotBlank String message) {
    }

    public record ChatResponse(String answer) {
    }
}
