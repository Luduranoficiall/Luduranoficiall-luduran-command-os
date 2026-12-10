# Luduran Command OS

Painel orquestrador sob medida em Java puro, sem frameworks, com fila de tarefas, estados, dependências, retries com limite, cancelamento, aprovação humana e trilha auditável.

## Honestidade da demonstração

A demonstração pública é simulada e vive em memória. Nenhum agente real, Drive, Gmail, CRM ou BI externo está ligado. O BI local usa dados fictícios. A IA opcional fica desligada por padrão e só pode sugerir texto quando houver chave e `COMMAND_OS_AI_ENABLED=true`; ela não usa ferramentas. Integrações reais são construídas e testadas somente na implantação do cliente.

## Preço

Implantação a partir de R$ 8.997, from US$ 1,800, desde € 1.500. Mensalidade de Operação do Command OS a partir de R$ 697/mês, from US$ 140/month, desde € 120/mes. Escopo inicial definido em contrato e custos de terceiros à parte.

Contato no WhatsApp: https://wa.me/5512996262600

## Rodar e testar

Requer JDK 17 ou maior.

```bash
./test.sh
javac -encoding UTF-8 -d out src/*.java
java -cp out LuduranCommandServer
```

## API

- `GET /api/health`
- `GET /api/workspace/status`, sempre desligado na demonstração
- `POST /api/orchestrate`, cria fluxo simulado
- `GET /api/tasks`
- `POST /api/tasks/run-next`
- `POST /api/tasks/approve?id=...`
- `POST /api/tasks/cancel?id=...`
- `POST /api/bi/analyze`, dados fictícios

## Limites

Sem persistência, autenticação, perfis ou integrações na demonstração. Reiniciar o processo apaga fila e auditoria. Produção exige banco, autenticação, autorização, segredos no servidor, observabilidade e critérios de aceite por integração.

Lucas Soares Duran, Luduranoficiall, CNPJ MEI 65.222.435/0001-26.
