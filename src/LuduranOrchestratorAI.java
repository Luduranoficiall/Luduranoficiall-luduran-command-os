import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LuduranOrchestratorAI {

    private final String geminiApiKey;
    private final HttpClient httpClient;
    private final List<String> executionLogs = new ArrayList<>();

    public LuduranOrchestratorAI(String geminiApiKey) {
        this.geminiApiKey = geminiApiKey == null ? "" : geminiApiKey.trim();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
        log("SISTEMA", "LuduranOrchestratorAI inicializado em Java Puro (JDK HttpClient).");
    }

    public record OrchestrationResult(
            String status,
            List<String> activatedAgents,
            String summary,
            List<String> logs,
            long latencyMs
    ) {}

    public OrchestrationResult executeCommand(String userPrompt) {
        long start = System.currentTimeMillis();
        String prompt = (userPrompt == null || userPrompt.isBlank())
                ? "Gerar resumo executivo geral da operacao."
                : userPrompt.trim();

        List<String> agents = detectAgents(prompt);
        for (String agent : agents) {
            log(agent, "Agente acionado para processar: \"" + truncate(prompt, 70) + "\"");
        }

        String aiResponse;
        String mode;

        if (!geminiApiKey.isEmpty()) {
            try {
                aiResponse = callGeminiApi(prompt, agents);
                mode = "GEMINI_LIVE";
                log("GEMINI-CORE", "Resposta gerada via Google Gemini API em tempo real.");
            } catch (Exception e) {
                aiResponse = buildSmartFallback(prompt, agents) + "\n[Aviso API: " + e.getMessage() + "]";
                mode = "LOCAL_RESILIENT";
                log("GEMINI-CORE", "Fallback local ativado: " + e.getMessage());
            }
        } else {
            aiResponse = buildSmartFallback(prompt, agents);
            mode = "DEMO_INTERATIVO";
            log("GEMINI-CORE", "Modo demonstracao interativo executado.");
        }

        long elapsed = System.currentTimeMillis() - start;
        return new OrchestrationResult(mode, agents, aiResponse, getRecentLogs(12), elapsed);
    }

    private List<String> detectAgents(String prompt) {
        String lower = prompt.toLowerCase();
        List<String> active = new ArrayList<>();
        active.add("GEMINI-CORE");

        if (lower.contains("youtube") || lower.contains("video") || lower.contains("roteiro") || lower.contains("canal")) {
            active.add("YOUTUBE-AGENT");
        }
        if (lower.contains("drive") || lower.contains("arquivo") || lower.contains("pasta") || lower.contains("contrato") || lower.contains("pdf")) {
            active.add("DRIVE-KEEPER");
        }
        if (lower.contains("foto") || lower.contains("imagem") || lower.contains("galeria") || lower.contains("midia")) {
            active.add("PHOTOS-INDEXER");
        }
        if (lower.contains("email") || lower.contains("e-mail") || lower.contains("gmail") || lower.contains("proposta")) {
            active.add("GMAIL-ROUTER");
        }
        if (lower.contains("reuniao") || lower.contains("reunião") || lower.contains("agenda") || lower.contains("meet") || lower.contains("horario")) {
            active.add("MEET-SCRIBE");
        }
        if (lower.contains("contato") || lower.contains("cliente") || lower.contains("lead") || lower.contains("whatsapp")) {
            active.add("CONTACTS-CRM");
        }
        if (lower.contains("bi") || lower.contains("dado") || lower.contains("faturamento") || lower.contains("venda") || lower.contains("kpi") || lower.contains("relatorio")) {
            active.add("BI-ANALYST");
        }

        if (active.size() == 1) {
            active.add("DRIVE-KEEPER");
            active.add("GMAIL-ROUTER");
            active.add("BI-ANALYST");
        }
        return active;
    }

    private String callGeminiApi(String prompt, List<String> agents) throws Exception {
        String systemInstruction = "Voce e o Nucleo de Comando da Luduran Command OS (Luduranoficiall). "
                + "Responda em Portugues (Brasil), de forma executiva e objetiva, detalhando o plano de acao "
                + "executado pelos seguintes agentes ativos: " + String.join(", ", agents) + ".";

        String jsonBody = "{"
                + "\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":\""
                + escapeJson(systemInstruction + "\n\nComando do Diretor: " + prompt)
                + "\"}]}]"
                + "}";

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="
                + geminiApiKey;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new RuntimeException("HTTP " + response.statusCode() + " na API Gemini");
        }
        return extractTextFromGeminiJson(response.body());
    }

    private String extractTextFromGeminiJson(String json) {
        String marker = "\"text\":";
        int idx = json.indexOf(marker);
        if (idx == -1) return "Resposta recebida do Gemini, mas sem campo text legivel.";
        int startQuote = json.indexOf('"', idx + marker.length());
        if (startQuote == -1) return "Formato inesperado.";
        StringBuilder sb = new StringBuilder();
        boolean escaped = false;
        for (int i = startQuote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                switch (c) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> {}
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    default -> sb.append(c);
                }
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String buildSmartFallback(String prompt, List<String> agents) {
        Map<String, String> actions = new LinkedHashMap<>();
        actions.put("YOUTUBE-AGENT", "Metricas de retencao e pauta de roteiro sincronizadas.");
        actions.put("DRIVE-KEEPER", "Pastas corporativas e contratos indexados para consulta rapida.");
        actions.put("PHOTOS-INDEXER", "Acervo visual e criativos catalogados por cliente.");
        actions.put("GMAIL-ROUTER", "Caixa de entrada triada com prioridade para propostas comerciais.");
        actions.put("MEET-SCRIBE", "Proximas pautas e atas de reunioes consolidadas.");
        actions.put("CONTACTS-CRM", "Base de contatos B2B e leads de WhatsApp atualizada.");
        actions.put("BI-ANALYST", "Indicadores de receita, margem e conversao recalculados.");

        StringBuilder sb = new StringBuilder();
        sb.append("Orquestracao concluida para: \"").append(prompt).append("\"\n\n");
        for (String agent : agents) {
            if (actions.containsKey(agent)) {
                sb.append("• [").append(agent).append("] ").append(actions.get(agent)).append("\n");
            }
        }
        return sb.toString().trim();
    }

    public synchronized void log(String agent, String message) {
        String entry = "[" + Instant.now().toString().substring(11, 19) + "] [" + agent + "] " + message;
        executionLogs.add(entry);
        if (executionLogs.size() > 100) {
            executionLogs.remove(0);
        }
    }

    public synchronized List<String> getRecentLogs(int limit) {
        int from = Math.max(0, executionLogs.size() - limit);
        return new ArrayList<>(executionLogs.subList(from, executionLogs.size()));
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }

    public static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "")
                .replace("\t", "\\t");
    }
}
