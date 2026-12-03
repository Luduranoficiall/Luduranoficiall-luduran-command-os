import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public class LuduranGoogleWorkspaceHub {

    public record ConnectorStatus(
            String id,
            String name,
            String role,
            String state,
            int itemsIndexed,
            String lastSyncUtc
    ) {}

    public Map<String, ConnectorStatus> getSnapshot() {
        String now = Instant.now().toString();
        Map<String, ConnectorStatus> map = new LinkedHashMap<>();

        map.put("youtube", new ConnectorStatus(
                "youtube", "YouTube Studio & Data", "Roteiros, metricas e retencao",
                "ONLINE", 48, now));
        map.put("drive", new ConnectorStatus(
                "drive", "Google Drive Corporativo", "Contratos PJ, propostas e pastas por cliente",
                "ONLINE", 184, now));
        map.put("photos", new ConnectorStatus(
                "photos", "Google Fotos", "Criativos, mockups e acervo visual",
                "ONLINE", 312, now));
        map.put("gmail", new ConnectorStatus(
                "gmail", "Gmail B2B", "Triagem de propostas e follow-up comercial",
                "ONLINE", 95, now));
        map.put("meet", new ConnectorStatus(
                "meet", "Agenda & Reunioes", "Pautas, atas e cronograma de entregas",
                "ONLINE", 27, now));
        map.put("contacts", new ConnectorStatus(
                "contacts", "Contatos & CRM", "Empresas, decisores e WhatsApp B2B",
                "ONLINE", 210, now));

        return map;
    }

    public String toJson() {
        Map<String, ConnectorStatus> snapshot = getSnapshot();
        StringBuilder sb = new StringBuilder("[");
        int i = 0;
        for (ConnectorStatus c : snapshot.values()) {
            if (i++ > 0) sb.append(",");
            sb.append("{")
              .append("\"id\":\"").append(LuduranOrchestratorAI.escapeJson(c.id())).append("\",")
              .append("\"name\":\"").append(LuduranOrchestratorAI.escapeJson(c.name())).append("\",")
              .append("\"role\":\"").append(LuduranOrchestratorAI.escapeJson(c.role())).append("\",")
              .append("\"state\":\"").append(LuduranOrchestratorAI.escapeJson(c.state())).append("\",")
              .append("\"itemsIndexed\":").append(c.itemsIndexed()).append(",")
              .append("\"lastSyncUtc\":\"").append(LuduranOrchestratorAI.escapeJson(c.lastSyncUtc())).append("\"")
              .append("}");
        }
        sb.append("]");
        return sb.toString();
    }
}
