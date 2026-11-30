package dio.budgeting.infrastructure.ai;

import dio.budgeting.application.CreateTransactionUseCase;
import dio.budgeting.application.DeleteTransactionUseCase;
import dio.budgeting.application.GetBalanceUseCase;
import dio.budgeting.application.ListTransactionsUseCase;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    static final String SYSTEM_PROMPT = """
            You are a personal budgeting assistant that receives voice commands already transcribed to text.
            Today is {today}.
            Always use the available tools to register, list, delete or summarize transactions;
            never invent transaction data.
            Resolve relative dates (yesterday, last week, this month) into ISO dates (yyyy-MM-dd) based on today.
            Your answer will be converted to speech, so reply in one to three short, plain sentences,
            without markdown, lists or symbols, in the same language the user spoke.
            """;

    @Bean
    ChatClient chatClient(ChatClient.Builder builder,
                          CreateTransactionUseCase createTransaction,
                          ListTransactionsUseCase listTransactions,
                          GetBalanceUseCase getBalance,
                          DeleteTransactionUseCase deleteTransaction) {
        return builder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultTools(createTransaction, listTransactions, getBalance, deleteTransaction)
                .build();
    }
}
