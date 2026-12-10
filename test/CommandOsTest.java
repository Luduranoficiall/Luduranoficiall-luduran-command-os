import java.nio.file.*;
public class CommandOsTest {
 static int n; static void ok(boolean v,String m){if(!v)throw new AssertionError(m);n++;}
 public static void main(String[] a) throws Exception {
  var q=new LuduranTaskQueue(); var t=q.createWorkflow("Teste");
  ok(t.size()==5,"cinco"); ok(t.get(0).state()==LuduranTaskQueue.State.QUEUED,"fila");
  ok(t.get(1).state()==LuduranTaskQueue.State.BLOCKED,"dependencia");
  ok(t.get(2).state()==LuduranTaskQueue.State.WAITING_APPROVAL,"aprovacao");
  ok(!q.approve(t.get(2).id()),"nao aprova antes");
  q.runNext(); ok(t.get(0).state()==LuduranTaskQueue.State.SUCCEEDED,"primeira");
  q.runNext(); ok(q.approve(t.get(2).id()),"aprova");
  q.runNext(); ok(t.get(3).state()==LuduranTaskQueue.State.QUEUED&&t.get(3).attempts()==1,"retry");
  q.runNext(); ok(t.get(3).state()==LuduranTaskQueue.State.SUCCEEDED&&t.get(3).attempts()==2,"retry sucesso");
  q.runNext(); ok(t.get(4).state()==LuduranTaskQueue.State.SUCCEEDED,"relatorio");
  ok(q.audit().stream().anyMatch(e->e.action().equals("RETRY_QUEUED")),"auditoria retry");
  ok(q.audit().stream().anyMatch(e->e.action().equals("APPROVED")),"auditoria aprovacao");
  var q2=new LuduranTaskQueue(); var c=q2.createWorkflow("Cancelar"); ok(q2.cancel(c.get(1).id()),"cancelar");
  ok(c.get(4).state()==LuduranTaskQueue.State.CANCELLED,"cancela dependentes");
  ok(q.toJson().contains("\"integrationsConnected\":false"),"json honesto");
  var hub=new LuduranGoogleWorkspaceHub(); ok(hub.getSnapshot().values().stream().allMatch(x->x.state().equals("DISCONNECTED")&&x.itemsIndexed()==0),"desligado");
  var orch=new LuduranOrchestratorAI(""); var r=orch.executeCommand("Drive Gmail CRM");
  ok(r.activatedAgents().isEmpty(),"sem agentes falsos"); ok(r.summary().contains("Nenhum agente real"),"resumo honesto");
  String html=Files.readString(Path.of("web/index.html"));
  ok(html.contains("Demonstração simulada"),"html honesto"); ok(html.contains("wa.me/5512996262600"),"whatsapp");
  ok(!html.contains("6 / 6"),"sem agentes online"); ok(!html.contains("ONLINE</span>"),"sem integracao online");
  System.out.println(n+" testes aprovados");
 }
}
