import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LuduranBIAnalystAI {

    public record MonthlyRecord(String month, double revenue, int leads, int closedDeals) {}

    public record BIReport(
            double totalRevenue,
            double averageTicket,
            double conversionRate,
            double momGrowthPercent,
            String anomalyAlert,
            String executiveAnswer,
            List<MonthlyRecord> series
    ) {}

    private final List<MonthlyRecord> defaultDataset = List.of(
            new MonthlyRecord("Jul", 28400.0, 140, 11),
            new MonthlyRecord("Ago", 33900.0, 168, 14),
            new MonthlyRecord("Set", 39200.0, 195, 17),
            new MonthlyRecord("Out", 44800.0, 224, 20),
            new MonthlyRecord("Nov", 53600.0, 276, 26),
            new MonthlyRecord("Dez", 68900.0, 340, 33)
    );

    public BIReport analyze(String question, List<MonthlyRecord> customData) {
        List<MonthlyRecord> data = (customData == null || customData.isEmpty()) ? defaultDataset : customData;

        double totalRev = 0;
        int totalLeads = 0;
        int totalDeals = 0;

        for (MonthlyRecord r : data) {
            totalRev += r.revenue();
            totalLeads += r.leads();
            totalDeals += r.closedDeals();
        }

        double avgTicket = totalDeals > 0 ? totalRev / totalDeals : 0;
        double convRate = totalLeads > 0 ? (totalDeals * 100.0) / totalLeads : 0;

        double momGrowth = 0;
        if (data.size() >= 2) {
            double prev = data.get(data.size() - 2).revenue();
            double curr = data.get(data.size() - 1).revenue();
            if (prev > 0) momGrowth = ((curr - prev) / prev) * 100.0;
        }

        String anomaly = detectAnomalies(data);
        String answer = answerQuestion(question, totalRev, avgTicket, convRate, momGrowth, anomaly, data);

        return new BIReport(totalRev, avgTicket, convRate, momGrowth, anomaly, answer, data);
    }

    private String detectAnomalies(List<MonthlyRecord> data) {
        double mean = data.stream().mapToDouble(MonthlyRecord::revenue).average().orElse(0);
        double variance = data.stream()
                .mapToDouble(r -> Math.pow(r.revenue() - mean, 2))
                .average()
                .orElse(0);
        double stdDev = Math.sqrt(variance);

        List<String> spikes = new ArrayList<>();
        for (MonthlyRecord r : data) {
            if (r.revenue() > mean + 1.25 * stdDev) {
                spikes.add(r.month() + " (R$ " + String.format(Locale.US, "%.0f", r.revenue()) + ")");
            }
        }
        if (spikes.isEmpty()) {
            return "Crescimento estavel dentro do desvio padrao esperado.";
        }
        return "Pico positivo acima da curva detectado em: " + String.join(", ", spikes);
    }

    private String answerQuestion(
            String question,
            double totalRev,
            double avgTicket,
            double convRate,
            double momGrowth,
            String anomaly,
            List<MonthlyRecord> data
    ) {
        String q = question == null ? "" : question.toLowerCase();
        MonthlyRecord last = data.get(data.size() - 1);

        if (q.contains("previs") || q.contains("projec") || q.contains("proximo") || q.contains("próximo")) {
            double projected = last.revenue() * (1 + Math.max(0.08, momGrowth / 100.0));
            return String.format(Locale.US,
                    "Projecao quantitativa para o proximo ciclo: R$ %.2f (baseado no ritmo atual de +%.1f%% MoM e conversao de %.1f%%).",
                    projected, momGrowth, convRate);
        }
        if (q.contains("ticket") || q.contains("convers")) {
            return String.format(Locale.US,
                    "Ticket medio consolidado em R$ %.2f com taxa de conversao de %.1f%% (%d contratos analisados).",
                    avgTicket, convRate, data.stream().mapToInt(MonthlyRecord::closedDeals).sum());
        }
        return String.format(Locale.US,
                "Receita acumulada: R$ %.2f | Crescimento ultimo mes: +%.1f%% | Conversao: %.1f%% | %s",
                totalRev, momGrowth, convRate, anomaly);
    }
}
