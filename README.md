<img src="assets/icon.svg" width="64" height="64" alt="WearFit">

# WearFit

App Android nativo (**Kotlin + Jetpack Compose + Room + Health Connect**) para controle de treinos de musculação com integração somente leitura ao **Galaxy Watch 4** (via Samsung Health → Health Connect).

---

## Funcionalidades (v1)

- **Catálogo de 873 exercícios em português (`exercicios-bd-ptbr`)**:
  - Importado uma única vez para o Room a partir de `app/src/main/assets/exercises-ptbr.json`.
  - Seletor com busca sem acentos, filtros por grupo muscular e equipamento, visualização das instruções e opção de criar exercício personalizado.
- **Fichas e Treino Livre (`PlansScreen`)**:
  - 3 fichas iniciais pré-configuradas (Treino A, B e C) mapeadas ao catálogo, sem reaparecer se você apagá-las.
  - Criar, editar e excluir fichas (com confirmação); adicionar, editar, reordenar (`↑`/`↓`) e remover exercícios.
  - Botão **Treino Livre** para começar um treino vazio e montar na hora.
- **Execução de Treino (`ActiveWorkoutScreen`)**:
  - **Tipo de série**: `T` (Trabalho), `F` (Falha) e `A` (Aquecimento — ignorado nos PRs/1RM e não dispara o descanso automático).
  - **Incremento rápido configurável** (`±1 kg`, `±2,5 kg`, `±5 kg`) + campo decimal livre e suporte a peso corporal (`0 kg` ou carga extra).
  - **PRs em tempo real (`Novo PR!`)** ao superar maior carga, 1RM estimado (Epley) ou repetições em peso corporal.
  - Adicionar, substituir ou remover exercícios durante o treino, com **Resumo Pós-Treino** e opção de atualizar a ficha original preservando metas dos exercícios inalterados.
  - Persistência contínua em rascunho no Room (sobrevive se o Android encerrar o app em segundo plano) + opção de manter tela ligada (`FLAG_KEEP_SCREEN_ON`).
- **Timer de Descanso em Segundo Plano (`RestTimerService`)**:
  - `ForegroundService` com `PARTIAL_WAKE_LOCK` para não atrasar com a tela apagada.
  - Notificação silenciosa em andamento com contagem regressiva e ações `+30s` / `Pular`; ao concluir, emite notificação (`USAGE_NOTIFICATION`, respeitando o modo silencioso sem pausar música no fone) e vibração.
- **Evolução & Gráficos (`ProgressScreen`)**:
  - Resumo dos últimos 7 e 30 dias, recordes pessoais por exercício (Maior Carga, 1RM estimado Epley, Máx. Reps) e gráfico nativo em Compose `Canvas` (Carga Máx., 1RM Est. e Volume).
- **Histórico & Health Connect Somente Leitura (`HistoryScreen`, `HealthScreen`)**:
  - Vincula automaticamente a sessão gravada pelo **Galaxy Watch 4** no Samsung Health (exigindo sobreposição ≥ 50% para não misturar com outras atividades) e importa **BPM médio, BPM máximo e calorias ativas** sem duplicar treinos.

---

## Como compilar e instalar no Android

### Opção 1 — Android Studio (local, USB ou Wi-Fi)
1. Abra a pasta `wearfit` no **Android Studio** (requer Gradle 9.3.1 / AGP 9.1.0 / Android SDK 36).
2. Ative **Depuração USB** ou **Depuração por Wi-Fi** nas *Opções do desenvolvedor* do seu Android.
3. Clique em **Run (`▶`)** ou rode pelo terminal:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```
   O APK é gerado em `app/build/outputs/apk/debug/app-debug.apk`.

### Opção 2 — GitHub Actions (APK na nuvem)
- A cada `push` para `main` (ou execução manual na aba **Actions** do GitHub), o workflow `.github/workflows/android-build.yml` executa os testes unitários e publica o artifact **`wearfit-debug-apk`** pronto para baixar e instalar no celular.

---

## Fluxo com Galaxy Watch 4

1. No celular, abra **Samsung Health → Configurações → Conexão Saúde (Health Connect)** e ative gravação de **Exercícios**, **Frequência cardíaca** e **Calorias ativas**.
2. Abra **WearFit → aba Saúde → Conectar Health Connect** e conceda as permissões de leitura.
3. Na academia, inicie o treino de musculação normalmente no **Watch 4** e registre séries/cargas/descanso no **WearFit**.
4. Ao finalizar (ou na próxima abertura da aba **Histórico** após o Samsung Health sincronizar), BPM médio/máximo e calorias ativas aparecem automaticamente no treino.
