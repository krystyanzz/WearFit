import test from "node:test"
import assert from "node:assert/strict"
import worker, { RateLimiter, handleCoachRequest } from "./index.ts"

const env = { OPENROUTER_API_KEY: "mock-secret", PRIMARY_MODEL: "model-a", FALLBACK_MODEL: "model-b" }
const messages = [{ role: "user", content: "Treino" }]
function request(body = { messages }, device = "abc", ip = "192.0.2.1", type = "application/json") {
  return new Request("https://example.org/v1/coach", {
    method: "POST", body: JSON.stringify(body),
    headers: { "Content-Type": type, "X-WearFit-Device": device, "CF-Connecting-IP": ip },
  })
}
const answer = (content = "Olá") => Response.json({ choices: [{ message: { content } }] })
const run = (req, send = async () => answer(), limiter = new RateLimiter(), config = env) =>
  handleCoachRequest(req, config, limiter, send)

test("health and preflight need no credentials", async () => {
  const url = "https://example.org/health"
  assert.deepEqual(await (await worker.fetch(new Request(url), {})).json(), { ok: true, service: "wearfit-coach-proxy" })
  const options = await worker.fetch(new Request(url, { method: "OPTIONS" }), {})
  assert.equal(options.status, 204)
  assert.match(options.headers.get("Access-Control-Allow-Headers"), /X-WearFit-Device/)
})

test("validation rejects bad roles, counts, text, media type and streamed UTF-8 overflow", async () => {
  for (const bad of [[], Array(15).fill(messages[0]), [null], [{ role: "tool", content: "x" }],
    [{ role: "user", content: 1 }], [{ role: "user", content: " " }]]) {
    assert.equal((await run(request({ messages: bad }))).status, 400)
  }
  assert.equal((await run(request({}, "", "", "text/plain"))).status, 415)
  for (const content of ["á".repeat(17000), "a".repeat(28001)]) {
    assert.equal((await run(request({ messages: [{ role: "user", content }] }))).status, 413)
  }
})

test("21st request blocked across rotated device IDs or IPs", async () => {
  const limiter = new RateLimiter()
  for (let i = 0; i < 20; i++) {
    assert.deepEqual(await (await run(request(), undefined, limiter)).json(), { content: "Olá", remaining: 19 - i })
  }
  for (const req of [request(undefined, "xyz"), request(undefined, "abc", "192.0.2.2")]) {
    const res = await run(req, undefined, limiter)
    const data = await res.json()
    assert.equal(res.status, 429)
    assert.equal(data.remaining, 0)
    assert.equal(data.error, "rate_limit")
    assert.match(data.message, /20 mensagens/)
    assert.equal(res.headers.get("Retry-After"), String(data.retryAfterSeconds))
  }
})

test("optional KV across instances and UTC reset with invalid device", async () => {
  const db = new Map()
  const config = { ...env, DAILY_LIMIT: "1", RATE_LIMIT_KV: {
    get: async key => db.get(key), put: async (key, value) => db.set(key, value),
  } }
  const take = time => new RateLimiter().take(request(undefined, "bad id"), config, time)
  assert.equal((await take(0)).allowed, true)
  assert.equal(db.size, 1)
  assert.equal((await take(86399999)).allowed, false)
  assert.equal((await take(86400000)).allowed, true)
})

for (const status of [429, 503]) {
  test(`retry ${status} once with fixed server parameters`, async () => {
    const calls = []
    const res = await run(request({ messages, model: "override", max_tokens: 9999 }), async (_, init) => {
      calls.push(JSON.parse(init.body))
      return calls.length === 1 ? new Response("private", { status }) : answer()
    })
    assert.deepEqual(await res.json(), { content: "Olá", remaining: 19 })
    assert.deepEqual(calls, ["model-a", "model-b"].map(model => ({ model, messages, max_tokens: 1600, temperature: 0.5 })))
  })
}

test("never returns upstream errors, secrets or model metadata", async () => {
  for (const send of [async () => { throw Error("private") }, async () => new Response("private", { status: 401 }),
    async () => answer("mock-secret"), async () => answer("model-a"), async () => new Response("broken")]) {
    const res = await run(request(), send)
    assert.equal(res.status, 502)
    assert.deepEqual(await res.json(), { error: "coach_unavailable" })
  }
})
