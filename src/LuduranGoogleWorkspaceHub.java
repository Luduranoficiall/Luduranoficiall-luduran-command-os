import java.util.LinkedHashMap;
import java.util.Map;

/** Catálogo honesto de integrações possíveis. Nenhuma está ligada na demonstração. */
public class LuduranGoogleWorkspaceHub {
    public record ConnectorStatus(String id, String name, String role, String state,
                                  int itemsIndexed, String lastSyncUtc) {}
    public Map<String, ConnectorStatus> getSnapshot() {
        Map<String, ConnectorStatus> map = new LinkedHashMap<>();
        map.put("drive", off("drive", "Arquivos e documentos", "Integração possível na implantação do cliente"));
        map.put("gmail", off("gmail", "E-mail", "Integração possível na implantação do cliente"));
        map.put("crm", off("crm", "CRM", "Integração possível na implantação do cliente"));
        map.put("bi", off("bi", "BI externo", "Integração possível na implantação do cliente"));
        return map;
    }
    private ConnectorStatus off(String id, String name, String role) {
        return new ConnectorStatus(id, name, role, "DISCONNECTED", 0, "");
    }
    public String toJson() {
        StringBuilder sb = new StringBuilder("["); int i = 0;
        for (ConnectorStatus c : getSnapshot().values()) {
            if (i++ > 0) sb.append(',');
            sb.append("{\"id\":\"").append(c.id()).append("\",\"name\":\"").append(LuduranOrchestratorAI.escapeJson(c.name()))
              .append("\",\"role\":\"").append(LuduranOrchestratorAI.escapeJson(c.role()))
              .append("\",\"state\":\"DISCONNECTED\",\"itemsIndexed\":0,\"lastSyncUtc\":\"\"}");
        }
        return sb.append(']').toString();
    }
}
