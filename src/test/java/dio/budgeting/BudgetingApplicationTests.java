package dio.budgeting;

import dio.budgeting.application.CreateTransactionUseCase;
import dio.budgeting.application.DeleteTransactionUseCase;
import dio.budgeting.application.GetBalanceUseCase;
import dio.budgeting.application.ListTransactionsUseCase;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:test-${random.uuid};DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BudgetingApplicationTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    CreateTransactionUseCase createTransaction;
    @Autowired
    ListTransactionsUseCase listTransactions;
    @Autowired
    GetBalanceUseCase getBalance;
    @Autowired
    DeleteTransactionUseCase deleteTransaction;

    @MockitoBean
    ChatModel chatModel;
    @MockitoBean
    TranscriptionModel transcriptionModel;
    @MockitoBean
    TextToSpeechModel textToSpeechModel;

    @Test
    void restCrudAndBalance() throws Exception {
        mvc.perform(post("/transactions").contentType(MediaType.APPLICATION_JSON).content("""
                        {"description":"Salary","amount":5000,"type":"INCOME","category":"salary","date":"2026-11-01"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
        mvc.perform(post("/transactions").contentType(MediaType.APPLICATION_JSON).content("""
                        {"description":"Rent","amount":1500,"type":"EXPENSE","category":"housing","date":"2026-11-05"}
                        """))
                .andExpect(status().isCreated());

        mvc.perform(get("/transactions").param("from", "2026-11-01").param("to", "2026-11-30")
                        .param("type", "EXPENSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].description").value("Rent"));

        mvc.perform(get("/transactions/balance").param("from", "2026-11-01").param("to", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(3500))
                .andExpect(jsonPath("$.expensesByCategory.housing").value(1500));

        mvc.perform(delete("/transactions/2")).andExpect(status().isNoContent());
        mvc.perform(delete("/transactions/2")).andExpect(status().isNotFound());
        mvc.perform(post("/transactions").contentType(MediaType.APPLICATION_JSON).content("""
                        {"description":"Bad","amount":-1,"type":"EXPENSE"}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void voiceFlowTranscribesCallsModelWithToolsAndReturnsMp3() throws Exception {
        byte[] mp3 = {1, 2, 3};
        when(transcriptionModel.transcribe(any(Resource.class))).thenReturn("I spent 30 on lunch today");
        when(chatModel.getDefaultOptions()).thenReturn(ToolCallingChatOptions.builder().build());
        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage("Done, lunch registered.")))));
        when(textToSpeechModel.call(anyString())).thenReturn(mp3);

        mvc.perform(multipart("/ai/voice")
                        .file(new MockMultipartFile("audio", "command.m4a", "audio/mp4", new byte[]{9, 9})))
                .andExpect(status().isOk())
                .andExpect(content().contentType("audio/mpeg"))
                .andExpect(content().bytes(mp3))
                .andExpect(header().string("X-Transcription", "I+spent+30+on+lunch+today"))
                .andExpect(header().string("X-Answer", "Done%2C+lunch+registered."));

        ArgumentCaptor<Resource> audio = ArgumentCaptor.forClass(Resource.class);
        verify(transcriptionModel).transcribe(audio.capture());
        assertThat(audio.getValue().getFilename()).isEqualTo("command.m4a");

        ArgumentCaptor<Prompt> prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(prompt.capture());
        assertThat(prompt.getValue().getContents()).contains("I spent 30 on lunch today", "Today is 20");
        ToolCallingChatOptions options = (ToolCallingChatOptions) prompt.getValue().getOptions();
        assertThat(options.getToolCallbacks())
                .extracting(cb -> cb.getToolDefinition().name())
                .containsExactlyInAnyOrder("createTransaction", "listTransactions", "getBalance", "deleteTransaction");

        verify(textToSpeechModel).call("Done, lunch registered.");
    }

    @Test
    void voiceErrorsAreReturnedAsProblemDetails() throws Exception {
        mvc.perform(multipart("/ai/voice")
                        .file(new MockMultipartFile("audio", "empty.mp3", "audio/mpeg", new byte[0])))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Audio file is empty"));

        when(transcriptionModel.transcribe(any(Resource.class)))
                .thenThrow(new org.springframework.ai.retry.NonTransientAiException("HTTP 401"));
        mvc.perform(multipart("/ai/voice")
                        .file(new MockMultipartFile("audio", "a.mp3", "audio/mpeg", new byte[]{1})))
                .andExpect(status().isBadGateway());
    }

    @Test
    void toolsExecuteUseCasesFromModelJson() {
        ToolCallback[] callbacks = MethodToolCallbackProvider.builder()
                .toolObjects(createTransaction, listTransactions, getBalance, deleteTransaction)
                .build()
                .getToolCallbacks();
        ToolCallback create = find(callbacks, "createTransaction");
        ToolCallback balance = find(callbacks, "getBalance");

        String created = create.call("""
                {"description":"Lunch","amount":30.5,"type":"EXPENSE","category":"food","date":"2026-11-20"}
                """);
        assertThat(created).contains("\"id\":1,", "\"category\":\"food\"", "\"date\":\"2026-11-20\"");

        String summary = balance.call("""
                {"from":"2026-11-01","to":"2026-11-30"}
                """);
        assertThat(summary).contains("\"totalExpense\":30.5", "\"balance\":-30.5");

        assertThat(create.getToolDefinition().inputSchema()).contains("INCOME", "EXPENSE");
    }

    private static ToolCallback find(ToolCallback[] callbacks, String name) {
        return Arrays.stream(callbacks)
                .filter(cb -> cb.getToolDefinition().name().equals(name))
                .findFirst()
                .orElseThrow();
    }
}
