# Arquitetura Técnica — Luduran Command OS

## 1. Visão Geral
Plataforma corporativa construída com **núcleo 100% em Java Puro (JDK 17+)**, sem frameworks externos, entregando orquestração multi-agente com Google Gemini, motor nativo de Business Intelligence e painel visual 5-em-1 servido diretamente pelo runtime Java.

## 2. Endpoints da API REST
- `GET /` — Interface visual 5-em-1 (`web/index.html`)
- `GET /api/health` — Saúde do servidor Java
- `GET /api/workspace/status` — Telemetria dos 6 conectores Google
- `POST /api/orchestrate` — IA #1 (`LuduranOrchestratorAI.java`)
- `POST /api/bi/analyze` — IA #2 (`LuduranBIAnalystAI.java`)
