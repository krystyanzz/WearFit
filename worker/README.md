# Proxy do Coach

Na pasta `worker/`, com Node.js 24 e uma conta Cloudflare, execute:

```sh
npm ci
npx wrangler login
npx wrangler secret put OPENROUTER_API_KEY
npx wrangler deploy
```

Cole a chave somente quando o Wrangler solicitar. Se ele perguntar se deve criar o Worker, confirme. Use a URL publicada para conferir `GET /health` e configure a raiz do servidor no `gradle.properties` antes de recompilar o app:

```properties
WEARFIT_COACH_PROXY_URL=https://wearfit-coach-proxy.SEU-SUBDOMINIO.workers.dev
```

O app acrescenta `/v1/coach`. Para testar sem recompilar, informe a URL nas preferências do Coach. Ao limpar esse campo, o app volta ao endereço da compilação. Sem servidor, ele usa a chave pessoal se houver ou as carteiras offline.

## Limites

O Worker funciona no plano gratuito sem KV. O limite padrão é de 20 chamadas por dispositivo e por IP até a meia-noite UTC. Dispositivos na mesma rede compartilham o limite de IP. Uma segunda consulta após pesquisa na web conta como outra chamada. A tentativa automática de contingência no servidor conta uma única vez.

Sem KV, os contadores ficam em memória por instância e podem reiniciar. Para compartilhar contadores, crie um namespace KV, descomente o bloco em `wrangler.toml`, preencha o ID e publique novamente. O KV armazena identificadores e IPs com expiração diária, tem cotas próprias e consistência eventual. Nenhum dos modos garante um limite global exato sob concorrência.

## Verificação local

Execute `npm test`, `npm run typecheck` e `npx wrangler deploy --dry-run`. Os testes simulam o serviço externo e dispensam credenciais.
