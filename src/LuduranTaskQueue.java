import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Fila demonstrativa em memoria.
 *
 * As tarefas sao simuladas e nao chamam Drive, Gmail, CRM, BI externo ou
 * qualquer ferramenta. O objetivo e provar estados, dependencias, retry,
 * cancelamento, aprovacao humana e trilha auditavel do motor.
 */
public final class LuduranTaskQueue {
    public enum State { WAITING_APPROVAL, BLOCKED, QUEUED, RUNNING, SUCCEEDED, FAILED, CANCELLED }

    public static final class Task {
        private final String id;
        private final String workflowId;
        private final String title;
        private final List<String> dependencies;
        private final int maxAttempts;
        private final int failuresBeforeSuccess;
        private final boolean requiresApproval;
        private State state;
        private int attempts;
        private String detail;
        private final Instant createdAt;
        private Instant updatedAt;

        private Task(String workflowId, String title, List<String> dependencies,
                     int maxAttempts, int failuresBeforeSuccess, boolean requiresApproval) {
            this.id = UUID.randomUUID().toString().substring(0, 8);
            this.workflowId = workflowId;
            this.title = title;
            this.dependencies = List.copyOf(dependencies);
            this.maxAttempts = maxAttempts;
            this.failuresBeforeSuccess = failuresBeforeSuccess;
            this.requiresApproval = requiresApproval;
            this.state = requiresApproval ? State.WAITING_APPROVAL : State.BLOCKED;
            this.detail = "Tarefa simulada, sem ferramenta externa ligada.";
            this.createdAt = Instant.now();
            this.updatedAt = createdAt;
        }
        public String id() { return id; }
        public String workflowId() { return workflowId; }
        public String title() { return title; }
        public List<String> dependencies() { return dependencies; }
        public int maxAttempts() { return maxAttempts; }
        public boolean requiresApproval() { return requiresApproval; }
        public State state() { return state; }
        public int attempts() { return attempts; }
        public String detail() { return detail; }
        public Instant createdAt() { return createdAt; }
        public Instant updatedAt() { return updatedAt; }
    }

    public record AuditEvent(long sequence, Instant at, String taskId, String action, String detail) {}

    private final Map<String, Task> tasks = new LinkedHashMap<>();
    private final List<AuditEvent> audit = new ArrayList<>();
    private long sequence;

    public synchronized List<Task> createWorkflow(String prompt) {
        String workflowId = UUID.randomUUID().toString().substring(0, 8);
        String label = prompt == null || prompt.isBlank() ? "Pedido demonstrativo" : prompt.trim();
        if (label.length() > 90) label = label.substring(0, 90);
        Task intake = add(new Task(workflowId, "Registrar pedido simulado: " + label, List.of(), 2, 0, false));
        Task classify = add(new Task(workflowId, "Classificar escopo com regras locais", List.of(intake.id), 2, 0, false));
        Task approval = add(new Task(workflowId, "Aprovação humana antes da etapa sensível", List.of(classify.id), 1, 0, true));
        Task execute = add(new Task(workflowId, "Executar etapa simulada com falha controlada", List.of(approval.id), 3, 1, false));
        Task report = add(new Task(workflowId, "Gerar relatório demonstrativo", List.of(execute.id), 2, 0, false));
        refresh();
        return List.of(intake, classify, approval, execute, report);
    }

    private Task add(Task task) {
        tasks.put(task.id, task);
        event(task, "CREATED", "Tarefa simulada criada.");
        return task;
    }

    public synchronized Task runNext() {
        refresh();
        Task task = tasks.values().stream().filter(t -> t.state == State.QUEUED).findFirst().orElse(null);
        if (task == null) return null;
        task.state = State.RUNNING;
        task.attempts++;
        touch(task);
        event(task, "RUNNING", "Tentativa " + task.attempts + " de " + task.maxAttempts + ".");
        if (task.attempts <= task.failuresBeforeSuccess) {
            if (task.attempts < task.maxAttempts) {
                task.state = State.QUEUED;
                task.detail = "Falha simulada registrada. Retry aguardando na fila.";
                event(task, "RETRY_QUEUED", task.detail);
            } else {
                task.state = State.FAILED;
                task.detail = "Falha simulada definitiva após o limite de tentativas.";
                event(task, "FAILED", task.detail);
            }
        } else {
            task.state = State.SUCCEEDED;
            task.detail = "Etapa simulada concluída localmente. Nenhuma integração foi chamada.";
            event(task, "SUCCEEDED", task.detail);
        }
        touch(task);
        refresh();
        return task;
    }

    public synchronized boolean approve(String id) {
        Task task = tasks.get(id);
        if (task == null || task.state != State.WAITING_APPROVAL) return false;
        if (!dependenciesSucceeded(task)) return false;
        task.state = State.SUCCEEDED;
        task.attempts = 1;
        task.detail = "Aprovado manualmente no painel demonstrativo.";
        touch(task);
        event(task, "APPROVED", task.detail);
        refresh();
        return true;
    }

    public synchronized boolean cancel(String id) {
        Task task = tasks.get(id);
        if (task == null || task.state == State.SUCCEEDED || task.state == State.CANCELLED) return false;
        cancelTree(task, "Cancelado manualmente.");
        refresh();
        return true;
    }

    private void cancelTree(Task task, String reason) {
        if (task.state == State.SUCCEEDED || task.state == State.CANCELLED) return;
        task.state = State.CANCELLED;
        task.detail = reason;
        touch(task);
        event(task, "CANCELLED", reason);
        for (Task other : tasks.values()) {
            if (other.dependencies.contains(task.id)) cancelTree(other, "Cancelado porque uma dependência foi cancelada.");
        }
    }

    private boolean dependenciesSucceeded(Task task) {
        return task.dependencies.stream().allMatch(id -> tasks.containsKey(id) && tasks.get(id).state == State.SUCCEEDED);
    }

    private void refresh() {
        for (Task task : tasks.values()) {
            if (task.state == State.BLOCKED && dependenciesSucceeded(task)) {
                task.state = State.QUEUED;
                touch(task);
                event(task, "QUEUED", "Dependências concluídas.");
            }
        }
    }

    private void touch(Task task) { task.updatedAt = Instant.now(); }
    private void event(Task task, String action, String detail) {
        audit.add(new AuditEvent(++sequence, Instant.now(), task.id, action, detail));
        if (audit.size() > 500) audit.remove(0);
    }

    public synchronized List<Task> tasks() { return List.copyOf(tasks.values()); }
    public synchronized List<AuditEvent> audit() { return List.copyOf(audit); }

    public synchronized String toJson() {
        StringBuilder sb = new StringBuilder("{\"mode\":\"SIMULATED\",\"integrationsConnected\":false,\"tasks\":[");
        int i = 0;
        for (Task t : tasks.values()) {
            if (i++ > 0) sb.append(',');
            sb.append("{\"id\":\"").append(esc(t.id)).append("\",\"workflowId\":\"").append(esc(t.workflowId))
              .append("\",\"title\":\"").append(esc(t.title)).append("\",\"state\":\"").append(t.state)
              .append("\",\"attempts\":").append(t.attempts).append(",\"maxAttempts\":").append(t.maxAttempts)
              .append(",\"requiresApproval\":").append(t.requiresApproval).append(",\"dependencies\":[");
            for (int j = 0; j < t.dependencies.size(); j++) {
                if (j > 0) sb.append(',');
                sb.append('\"').append(esc(t.dependencies.get(j))).append('\"');
            }
            sb.append("],\"detail\":\"").append(esc(t.detail)).append("\",\"createdAt\":\"").append(t.createdAt)
              .append("\",\"updatedAt\":\"").append(t.updatedAt).append("\"}");
        }
        sb.append("],\"audit\":[");
        for (int j = 0; j < audit.size(); j++) {
            AuditEvent e = audit.get(j);
            if (j > 0) sb.append(',');
            sb.append("{\"sequence\":").append(e.sequence()).append(",\"at\":\"").append(e.at())
              .append("\",\"taskId\":\"").append(esc(e.taskId())).append("\",\"action\":\"").append(esc(e.action()))
              .append("\",\"detail\":\"").append(esc(e.detail())).append("\"}");
        }
        return sb.append("]}").toString();
    }

    private static String esc(String s) { return LuduranOrchestratorAI.escapeJson(s); }
}
