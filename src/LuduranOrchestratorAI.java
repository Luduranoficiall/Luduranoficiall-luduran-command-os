import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/** Planeja uma fila demonstrativa. IA, quando ligada, só sugere texto e não usa ferramentas. */
public class LuduranOrchestratorAI {
    private final String geminiApiKey;
    private final boolean aiEnabled;
    private final LuduranTaskQueue queue = new LuduranTaskQueue();
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public LuduranOrchestratorAI(String geminiApiKey) {
        this.geminiApiKey = geminiApiKey == null ? "" : geminiApiKey.trim();
        this.aiEnabled = "true".equalsIgnoreCase(System.getenv("COMMAND_OS_AI_ENABLED")) && !this.geminiApiKey.isEmpty();
    }

    public record OrchestrationResult(String status, List<String> activatedAgents, String summary,
                                      List<String> logs, long latencyMs) {}

    public LuduranTaskQueue queue() { return queue; }
    public boolean aiEnabled() { return aiEnabled; }

    public OrchestrationResult executeCommand(String userPrompt) {
        long start = System.currentTimeMillis();
        String prompt = userPrompt == null || userPrompt.isBlank() ? "Pedido demonstrativo" : userPrompt.trim();
        List<LuduranTaskQueue.Task> created = queue.createWorkflow(prompt);
        String suggestion = "IA desligada. A fila local foi criada sem chamar modelo nem integrações.";
        String status = "SIMULATED_QUEUE";
        if (aiEnabled) {
            try {
                suggestion = "Sugestão de texto da IA, sem execução de ferramentas: " + callGeminiApi(prompt);
                status = "SIMULATED_QUEUE_WITH_AI_SUGGESTION";
            } catch (Exception e) {
                System.err.println("[COMMAND-OS] IA opcional indisponível (" + e.getClass().getSimpleName() + ").");
                suggestion = "IA opcional indisponível. A fila local simulada continua funcionando.";
            }
        }
        String summary = "Fluxo demonstrativo criado com " + created.size() + " tarefas. "
                + "Nenhum agente real, Drive, Gmail, CRM ou BI externo foi acionado. " + suggestion;
        List<String> logs = queue.audit().stream().skip(Math.max(0, queue.audit().size() - 12))
                .map(e -> e.sequence() + " " + e.action() + " " + e.taskId() + " " + e.detail()).toList();
        return new OrchestrationResult(status, List.of(), summary, logs, System.currentTimeMillis() - start);
    }

    private String callGeminiApi(String prompt) throws Exception {
        String instruction = "Sugira em português, em até três frases, como revisar este pedido. "
                + "Não afirme que executou ações, acessou arquivos ou usou ferramentas. Pedido: " + prompt;
        String body = "{\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":\"" + escapeJson(instruction) + "\"}]}]}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json; charset=UTF-8")
                .header("x-goog-api-key", geminiApiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new RuntimeException("IA indisponível");
        String marker = "\"text\":";
        int idx = response.body().indexOf(marker);
        if (idx < 0) return "Resposta sem texto legível.";
        int start = response.body().indexOf('"', idx + marker.length());
        StringBuilder sb = new StringBuilder(); boolean esc = false;
        for (int i = start + 1; i < response.body().length(); i++) {
            char c = response.body().charAt(i);
            if (esc) { sb.append(c == 'n' ? '\n' : c); esc = false; }
            else if (c == '\\') esc = true;
            else if (c == '"') break;
            else sb.append(c);
        }
        return sb.toString();
    }

    public static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> { }
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> sb.append(c < 0x20 ? String.format("\\u%04x", (int) c) : String.valueOf(c));
            }
        }
        return sb.toString();
    }
}
