### O que o projeto faz

API de orçamento pessoal controlada por voz. A pessoa envia um áudio ("gastei 35 reais no almoço hoje"), a API transcreve o áudio, o modelo de IA escolhe qual caso de uso executar (registrar, listar, excluir ou resumir transações), o caso de uso grava/consulta o banco e a resposta final volta em áudio WAV.

```
áudio ──► TranscriptionModel ──► ChatClient + @Tool (casos de uso) ──► TextToSpeechModel ──► WAV
                                          │
                                          ▼
                               TransactionRepository (JPA/H2)
```

Arquitetura em camadas (o modelo só alcança o domínio através dos casos de uso):

| Camada | Pacote | Conteúdo |
|---|---|---|
| Domínio | `dio.budgeting.domain` | `Transaction` (sempre válida), `TransactionType`, contrato `TransactionRepository` |
| Aplicação | `dio.budgeting.application` | `CreateTransactionUseCase`, `ListTransactionsUseCase`, `GetBalanceUseCase`, `DeleteTransactionUseCase` — usados pelo REST **e** expostos como `@Tool` |
| Infraestrutura | `dio.budgeting.infrastructure` | `persistence` (adapter JPA), `web` (controllers REST e de IA), `ai` (`ChatClient` e `VoiceAssistant`) |

### Tecnologias

Java 17 · Spring Boot 3.5 · Spring AI 1.1 (Google Gemini: `gemini-2.5-flash` para chat e transcrição, `gemini-2.5-flash-preview-tts` para voz) · Spring Data JPA · H2 · JUnit 5 / Mockito / MockMvc · Maven Wrapper.

### Como executar

Pré-requisitos: JDK 17+ e uma chave da API do Gemini (gere em https://aistudio.google.com/apikey) (não é preciso instalar o Maven).

```powershell
# Windows (PowerShell)
$env:GEMINI_API_KEY = "sua-chave"
.\mvnw.cmd spring-boot:run
```

```bash
# Linux / macOS
export GEMINI_API_KEY=sua-chave
./mvnw spring-boot:run
```

A API sobe em `http://localhost:8080`. O console do H2 fica em `/h2-console` (JDBC URL `jdbc:h2:mem:budgeting`, usuário `sa`). Modelos, voz e formato de áudio são configurados em `src/main/resources/application.properties`.

### Endpoints

| Método | Rota | Descrição |
|---|---|---|
| POST | `/ai/voice` | multipart `audio` (mp3, m4a, wav, webm…) → resposta em `audio/wav`; cabeçalhos `X-Transcription` e `X-Answer` (URL-encoded) |
| POST | `/ai/chat` | `{"message": "..."}` → `{"answer": "..."}` — mesmo fluxo de tool calling, sem áudio |
| POST | `/ai/speech` | `{"message": "..."}` → texto convertido em WAV |
| POST | `/transactions` | cria transação |
| GET | `/transactions?from=&to=&type=` | lista por período (padrão: mês atual) e tipo |
| GET | `/transactions/balance?from=&to=` | receitas, despesas, saldo e despesas por categoria |
| DELETE | `/transactions/{id}` | exclui transação |

### Como testar o fluxo principal

```bash
# 1. Comando de voz (grave um áudio, ex.: "recebi 5 mil de salário hoje")
curl -X POST http://localhost:8080/ai/voice -F "audio=@comando.mp3" -D - -o resposta.wav

# 2. Mesmo fluxo por texto
curl -X POST http://localhost:8080/ai/chat -H "Content-Type: application/json" \
     -d '{"message":"Gastei 35 reais com almoço ontem"}'
curl -X POST http://localhost:8080/ai/chat -H "Content-Type: application/json" \
     -d '{"message":"Quanto gastei este mês com comida?"}'

# 3. Conferir pelo REST
curl http://localhost:8080/transactions
curl http://localhost:8080/transactions/balance
```

Testes automatizados (não precisam de chave do Gemini, os modelos são mockados):

```bash
./mvnw test
```

Cobrem os casos de uso, os endpoints REST, o fluxo completo de voz (transcrição → ChatClient com as 4 tools → TTS), a execução das tools a partir do JSON gerado pelo modelo e o tratamento de erros.

### Melhorias implementadas

- **Novas tools**: `getBalance` (saldo com despesas por categoria) e `deleteTransaction`, além de criar e listar.
- **Validações no domínio**: descrição obrigatória, valor positivo, tipo obrigatório; categoria normalizada e data padrão = hoje.
- **Respostas melhores da IA**: o prompt de sistema informa a data atual (para resolver "ontem", "semana passada"), exige o uso das tools e pede respostas curtas, sem markdown, no idioma da pessoa — ideais para virar voz.
- **Datas ISO nas respostas das tools** (`IsoDateToolResultConverter`), em vez de arrays `[2026,11,30]`.
- **Erros padronizados** (`ProblemDetail`): 400 para dados inválidos, 404 para transação inexistente, 502 para falhas do provedor de IA (ex.: chave inválida).
- **Endpoint `/ai/chat`** para testar o tool calling sem gravar áudio.
- **Testes** para os principais fluxos.

### O que aprendi

- Integrar IA sem furar a arquitetura: os mesmos casos de uso servem ao REST e ao modelo, via `@Tool`, então regras de negócio e validações valem para os dois caminhos.
- Descrições de `@Tool`/`@ToolParam` e o prompt de sistema são parte do "contrato" com o modelo e influenciam diretamente a qualidade das chamadas.
- `TranscriptionModel` e `TextToSpeechModel` abstraem o provedor; como o Spring AI não traz essas implementações para o Gemini, `GeminiTranscriptionModel` e `GeminiTextToSpeechModel` adaptam o SDK do Gemini a essas interfaces, e o resto do código não mudou.
- Mockar `ChatModel`, `TranscriptionModel` e `TextToSpeechModel` permite testar todo o fluxo sem custo e sem rede.