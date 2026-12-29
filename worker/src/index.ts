interface Env {
  OPENROUTER_API_KEY: string
  PRIMARY_MODEL: string
  FALLBACK_MODEL: string
  DAILY_LIMIT?: string
  RATE_LIMIT_KV?: KVNamespace
}

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, X-WearFit-Client, X-WearFit-Device",
}
const json = (body: unknown, status = 200, headers = {}) =>
  Response.json(body, { status, headers: { ...cors, "Cache-Control": "no-store", ...headers } })
const unavailable = () => json({ error: "coach_unavailable" }, 502)
const maxBytes = 32_768

async function readMessages(request: Request) {
  const invalid = () => json({ error: "invalid_messages" }, 400)
  const oversized = () => json({ error: "payload_too_large" }, 413)
  if (request.headers.get("Content-Type")?.split(";")[0].trim().toLowerCase() !== "application/json")
    return json({ error: "unsupported_media_type" }, 415)
  if (Number(request.headers.get("Content-Length")) > maxBytes) return oversized()
  const reader = request.body?.getReader()
  if (!reader) return invalid()
  try {
    const bytes = new Uint8Array(maxBytes)
    let size = 0
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      if (size + value.length > maxBytes) {
        void reader.cancel().catch(() => {})
        return oversized()
      }
      bytes.set(value, size)
      size += value.length
    }
    const messages = JSON.parse(new TextDecoder("utf-8", { fatal: true, ignoreBOM: false }).decode(bytes.subarray(0, size)))?.messages
    if (!Array.isArray(messages) || !messages.length || messages.length > 14) return invalid()
    const clean: { role: string; content: string }[] = []
    let chars = 0
    for (const message of messages) {
      const { role, content } = message ?? {}
      if (!["system", "user", "assistant"].includes(role) || typeof content !== "string" || !content.trim())
        return invalid()
      chars += content.length
      if (chars > 28_000) return oversized()
      clean.push({ role, content })
    }
    return clean
  } catch {
    return invalid()
  }
}

export class RateLimiter {
  private counts = new Map<string, number>()
  private day = -1

  async take(request: Request, env: Env, now = Date.now()) {
    const day = Math.floor(now / 86_400_000)
    const retryAfterSeconds = Math.ceil(((day + 1) * 86_400_000 - now) / 1000)
    const configured = Number(env.DAILY_LIMIT)
    const limit = Number.isSafeInteger(configured) && configured > 0 ? configured : 20
    const device = request.headers.get("X-WearFit-Device")?.trim()
    const ip = request.headers.get("CF-Connecting-IP") || "local"
    const keys = [`${day}:ip:${ip}`]
    if (device && /^[a-zA-Z0-9_-]{1,80}$/.test(device)) keys.push(`${day}:device:${device}`)

    const kv = env.RATE_LIMIT_KV
    const stored = kv ? await Promise.all(keys.map(key => kv.get(key))) : []
    // Avoid an await between checking and reserving both counters within this isolate.
    if (day !== this.day) {
      this.counts.clear()
      this.day = day
    }
    const counts = keys.map((key, i) => Math.max(this.counts.get(key) ?? 0, Number(stored[i]) || 0))
    const used = Math.max(...counts)
    if (used >= limit) return { allowed: false, remaining: 0, retryAfterSeconds, limit }
    keys.forEach((key, i) => {
      if (this.counts.size >= 50_000) this.counts.delete(this.counts.keys().next().value!)
      this.counts.set(key, counts[i] + 1)
    })
    if (kv) {
      await Promise.all(keys.map((key, i) =>
        kv.put(key, String(counts[i] + 1), { expirationTtl: Math.max(60, retryAfterSeconds) })
      ))
    }
    return { allowed: true, remaining: limit - used - 1, retryAfterSeconds, limit }
  }
}

const limiter = new RateLimiter()

export async function handleCoachRequest(
  request: Request, env: Env, rateLimiter = limiter, send: typeof fetch = fetch,
): Promise<Response> {
  try {
    const messages = await readMessages(request)
    if (messages instanceof Response) return messages
    if (!env.OPENROUTER_API_KEY) return unavailable()
    const { allowed, remaining, retryAfterSeconds, limit } = await rateLimiter.take(request, env)
    if (!allowed) {
      return json({
        error: "rate_limit",
        message: `Limite diário de ${limit} mensagens atingido. Volte amanhã ou continue usando as 100 carteiras offline.`,
        remaining, retryAfterSeconds,
      }, 429, { "Retry-After": String(retryAfterSeconds) })
    }

    for (const model of new Set([env.PRIMARY_MODEL, env.FALLBACK_MODEL])) {
      const response = await send("https://openrouter.ai/api/v1/chat/completions", {
        method: "POST",
        redirect: "error",
        signal: AbortSignal.timeout(20_000),
        headers: {
          Authorization: `Bearer ${env.OPENROUTER_API_KEY}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ model, messages, temperature: 0.5, max_tokens: 1600 }),
      })
      if (!response.ok) {
        await response.body?.cancel()
        if (response.status === 429 || response.status >= 500) continue
        return unavailable()
      }
      const result = await response.json<{ choices?: { message?: { content?: unknown } }[] }>()
      const content = result.choices?.[0]?.message?.content
      if (typeof content !== "string" || !content.trim() ||
          [env.OPENROUTER_API_KEY, env.PRIMARY_MODEL, env.FALLBACK_MODEL].some(value => value && content.includes(value)) ||
          /openrouter|qwen|✦/i.test(content)) return unavailable()
      return json({ content: content.trim(), remaining })
    }
    return unavailable()
  } catch {
    return unavailable()
  }
}

export default {
  async fetch(request: Request, env: Env) {
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: cors })
    const path = new URL(request.url).pathname
    if (path === "/health" && request.method === "GET")
      return json({ ok: true, service: "wearfit-coach-proxy" })
    if (path === "/v1/coach" && request.method === "POST") return handleCoachRequest(request, env)
    return json({ error: "not_found" }, 404)
  },
}
