# Arquitetura do Luduran Command OS

## Núcleo

Java puro com `com.sun.net.httpserver`, zero dependências de runtime. `LuduranTaskQueue` concentra estado e regras de forma sincronizada. `LuduranOrchestratorAI` cria o fluxo demonstrativo e mantém a IA opcional desligada por padrão. `LuduranGoogleWorkspaceHub` é apenas catálogo de integrações possíveis, todas desconectadas. `LuduranBIAnalystAI` calcula indicadores sobre série fictícia local.

## Estados e regras

`WAITING_APPROVAL`, `BLOCKED`, `QUEUED`, `RUNNING`, `SUCCEEDED`, `FAILED` e `CANCELLED`. Uma tarefa bloqueada só entra na fila quando todas as dependências terminam. Aprovação exige dependências concluídas. Falha simulada abaixo do limite volta para a fila e registra retry. Cancelamento alcança dependentes ainda não concluídos. Toda transição relevante gera evento sequencial de auditoria em memória.

## Segurança e produção

Chave de IA somente por ambiente e nunca na URL. Corpo de requisição limitado, cabeçalhos básicos de segurança e erros externos sem detalhe interno. A demonstração não tem autenticação nem persistência e não deve receber dados reais. A implantação do cliente precisa definir banco, identidade, perfis, retenção de auditoria, segredos, limites de uso, backups e testes de cada integração.

## Testes

`./test.sh` compila código e testes e prova fila, dependências, aprovação, retry, cancelamento em árvore, auditoria, integrações desligadas, ausência de agentes falsos, aviso simulado e WhatsApp.
