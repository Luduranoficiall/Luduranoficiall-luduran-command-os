import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

public class LuduranCommandServer {

    private static final int DEFAULT_PORT = 8080;

    /** Teto do corpo de requisicao aceito nas rotas POST (prompt/pergunta sao textos curtos). */
    private static final int MAX_BODY_BYTES = 64 * 1024;

    /** Cache em memoria do painel: evita ler web/index.html do disco a cada acesso. */
    private static volatile byte[] cachedIndexHtml;

    public static void main(String[] args) throws IOException {
        int port = resolvePort();
        String geminiKey = System.getenv("GEMINI_API_KEY");

        LuduranOrchestratorAI orchestrator = new LuduranOrchestratorAI(geminiKey);
        LuduranBIAnalystAI biAnalyst = new LuduranBIAnalystAI();
        LuduranGoogleWorkspaceHub workspaceHub = new LuduranGoogleWorkspaceHub();

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(16));

        server.createContext("/", exchange -> {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJson(exchange, 405, "{\"error\":\"Method Not Allowed\"}");
                return;
            }
            byte[] html = loadIndexHtml();
            if (html != null) {
                applySecurityHeaders(exchange);
                exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
                exchange.sendResponseHeaders(200, html.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(html);
                }
            } else {
                String msg = "<h1>Luduran Command OS (Java Core Online)</h1>"
                        + "<p>Adicione o arquivo <code>web/index.html</code> para carregar o painel 5-em-1.</p>";
                byte[] bytes = msg.getBytes(StandardCharsets.UTF_8);
                applySecurityHeaders(exchange);
                exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            }
        });

        server.createContext("/api/health", exchange -> {
            String json = "{\"service\":\"Luduran Command OS\",\"engine\":\"Pure Java JDK\",\"status\":\"ONLINE\",\"mode\":\"SIMULATED\",\"integrationsConnected\":false,\"aiEnabled\":" + orchestrator.aiEnabled() + "}";
            sendJson(exchange, 200, json);
        });

        server.createContext("/api/workspace/status", exchange -> {
            sendJson(exchange, 200, workspaceHub.toJson());
        });

        server.createContext("/api/orchestrate", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendCorsPreflight(exchange);
                return;
            }
            String body = readBody(exchange);
            String prompt = extractJsonField(body, "prompt");
            LuduranOrchestratorAI.OrchestrationResult res = orchestrator.executeCommand(prompt);

            String json = "{"
                    + "\"status\":\"" + LuduranOrchestratorAI.escapeJson(res.status()) + "\","
                    + "\"latencyMs\":" + res.latencyMs() + ","
                    + "\"activatedAgents\":" + toJsonStringArray(res.activatedAgents()) + ","
                    + "\"summary\":\"" + LuduranOrchestratorAI.escapeJson(res.summary()) + "\","
                    + "\"logs\":" + toJsonStringArray(res.logs())
                    + "}";
            sendJson(exchange, 200, json);
        });

        server.createContext("/api/tasks", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String query = exchange.getRequestURI().getRawQuery();
            String id = "";
            if (query != null) for (String part : query.split("&")) if (part.startsWith("id=")) id = java.net.URLDecoder.decode(part.substring(3), StandardCharsets.UTF_8);
            if (path.endsWith("/run-next") && "POST".equalsIgnoreCase(exchange.getRequestMethod())) orchestrator.queue().runNext();
            else if (path.endsWith("/approve") && "POST".equalsIgnoreCase(exchange.getRequestMethod())) orchestrator.queue().approve(id);
            else if (path.endsWith("/cancel") && "POST".equalsIgnoreCase(exchange.getRequestMethod())) orchestrator.queue().cancel(id);
            sendJson(exchange, 200, orchestrator.queue().toJson());
        });

        server.createContext("/api/bi/analyze", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendCorsPreflight(exchange);
                return;
            }
            String body = readBody(exchange);
            String question = extractJsonField(body, "question");
            LuduranBIAnalystAI.BIReport report = biAnalyst.analyze(question, null);

            StringBuilder seriesJson = new StringBuilder("[");
            for (int i = 0; i < report.series().size(); i++) {
                LuduranBIAnalystAI.MonthlyRecord r = report.series().get(i);
                if (i > 0) seriesJson.append(",");
                seriesJson.append(String.format(Locale.US,
                        "{\"month\":\"%s\",\"revenue\":%.2f,\"leads\":%d,\"closedDeals\":%d}",
                        r.month(), r.revenue(), r.leads(), r.closedDeals()));
            }
            seriesJson.append("]");

            String json = String.format(Locale.US,
                    "{\"simulated\":true,\"totalRevenue\":%.2f,\"averageTicket\":%.2f,\"conversionRate\":%.2f,"
                    + "\"momGrowthPercent\":%.2f,\"anomalyAlert\":\"%s\",\"executiveAnswer\":\"%s\",\"series\":%s}",
                    report.totalRevenue(),
                    report.averageTicket(),
                    report.conversionRate(),
                    report.momGrowthPercent(),
                    LuduranOrchestratorAI.escapeJson(report.anomalyAlert()),
                    LuduranOrchestratorAI.escapeJson(report.executiveAnswer()),
                    seriesJson);

            sendJson(exchange, 200, json);
        });

        server.start();
        System.out.println("======================================================");
        System.out.println(" Luduran Command OS (Java Puro) ONLINE na porta " + port);
        System.out.println(" Acesse no navegador: http://localhost:" + port);
        System.out.println("======================================================");
    }

    private static int resolvePort() {
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            try { return Integer.parseInt(envPort.trim()); } catch (NumberFormatException ignored) {}
        }
        return DEFAULT_PORT;
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            // Le no maximo MAX_BODY_BYTES: sem teto, um corpo gigante
            // esgotaria a memoria do processo (readAllBytes ilimitado).
            return new String(is.readNBytes(MAX_BODY_BYTES), StandardCharsets.UTF_8);
        }
    }

    /** Cabecalhos basicos de seguranca em toda resposta (HTML e JSON). */
    private static void applySecurityHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
        exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
    }

    /** Le web/index.html uma unica vez e mantem os bytes em memoria. */
    private static byte[] loadIndexHtml() {
        byte[] cached = cachedIndexHtml;
        if (cached == null) {
            synchronized (LuduranCommandServer.class) {
                cached = cachedIndexHtml;
                if (cached == null) {
                    Path webFile = Path.of("web", "index.html");
                    if (Files.exists(webFile)) {
                        try {
                            cached = Files.readAllBytes(webFile);
                            cachedIndexHtml = cached;
                        } catch (IOException ignored) {
                            // Sem painel em disco: o handler usa a mensagem padrao.
                        }
                    }
                }
            }
        }
        return cached;
    }

    private static void sendCorsPreflight(HttpExchange exchange) throws IOException {
        applySecurityHeaders(exchange);
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        exchange.sendResponseHeaders(204, -1);
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        applySecurityHeaders(exchange);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String toJsonStringArray(List<String> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(LuduranOrchestratorAI.escapeJson(items.get(i))).append("\"");
        }
        sb.append("]");
        return sb.toString();
    }

    private static String extractJsonField(String json, String field) {
        if (json == null || json.isBlank()) return "";
        String key = "\"" + field + "\"";
        int idx = json.indexOf(key);
        if (idx == -1) return "";
        int colon = json.indexOf(':', idx + key.length());
        if (colon == -1) return "";
        int startQuote = json.indexOf('"', colon + 1);
        if (startQuote == -1) return "";
        StringBuilder sb = new StringBuilder();
        boolean esc = false;
        for (int i = startQuote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (esc) {
                sb.append(c);
                esc = false;
            } else if (c == '\\') {
                esc = true;
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
