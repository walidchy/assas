import assert from "node:assert/strict";
import { test } from "node:test";
import { createHandler as signup } from "../api/signup.js";
import { createHandler as stats } from "../api/stats.js";
import { normalizePhone } from "../lib/phone.js";
import { createStore, memoryStore } from "../lib/store.js";
import { call } from "./helpers.js";

const durable = () => Object.assign(memoryStore(), { durable: true });

test("Moroccan mobile numbers end up in one form", () => {
  for (const typed of ["0612345678", "06 12 34 56 78", "06-12-34-56-78", "+212612345678", "00212612345678", "212612345678", "٠٦١٢٣٤٥٦٧٨"]) {
    assert.equal(normalizePhone(typed), "+212612345678", typed);
  }
  assert.equal(normalizePhone("0712345678"), "+212712345678");
  assert.equal(normalizePhone("+33612345678"), "+33612345678", "parents abroad keep their own number");
  for (const bad of ["", "abc", "0512345678", "061234567", "06123456789", "+2125123456789", "12345", null, 612345678]) {
    assert.equal(normalizePhone(bad), null, String(bad));
  }
});

test("a signup is stored once, with only what the form shows", async () => {
  const store = durable();
  const handler = signup({ store, env: {}, now: () => new Date("2026-12-30T12:00:00Z") });

  const first = await call(handler, { body: { phone: "06 12 34 56 78", grade: "P4", lang: "fr", consent: true, extra: "ignored" } });
  assert.deepEqual([first.status, first.json], [200, { ok: true, already: false }]);
  assert.deepEqual(store.hash("assas:signup:+212612345678"), { at: "2026-12-30T12:00:00.000Z", grade: "P4", lang: "fr" });

  const again = await call(handler, { body: { phone: "+212612345678", consent: true } });
  assert.deepEqual(again.json, { ok: true, already: true });
  assert.equal(await store.setSize("assas:signups"), 1);
});

test("signup refuses a missing consent, a bad number, and a store that would forget", async () => {
  const handler = signup({ store: durable(), env: {} });
  assert.equal((await call(handler, { body: { phone: "0612345678" } })).json.error, "consent_required");
  assert.equal((await call(handler, { body: { phone: "0612345678", consent: "yes" } })).json.error, "consent_required");
  assert.equal((await call(handler, { body: { phone: "hello", consent: true } })).json.error, "invalid_phone");
  assert.equal((await call(handler, { method: "GET" })).status, 405);
  assert.equal((await call(handler, { body: { phone: "0612345678", consent: true }, headers: { origin: "https://evil.example" } })).status, 403);

  const forgetful = signup({ store: memoryStore(), env: {} });
  const res = await call(forgetful, { body: { phone: "0612345678", consent: true } });
  assert.deepEqual([res.status, res.json.error], [503, "not_configured"]);
});

test("one visitor cannot flood the list", async () => {
  const handler = signup({ store: durable(), env: {} });
  for (let i = 0; i < 8; i++) {
    assert.equal((await call(handler, { body: { phone: `061234567${i}`, consent: true }, ip: "5.5.5.5" })).status, 200);
  }
  assert.equal((await call(handler, { body: { phone: "0612345699", consent: true }, ip: "5.5.5.5" })).status, 429);
});

test("stats are for the owner only", async () => {
  const store = durable();
  await call(signup({ store, env: {} }), { body: { phone: "0612345678", consent: true } });
  const handler = stats({ store, env: { ASSAS_ADMIN_KEY: "long-secret" } });

  assert.equal((await call(handler, { method: "GET" })).status, 401);
  assert.equal((await call(handler, { method: "GET", headers: { authorization: "Bearer wrong" } })).status, 401);
  const ok = await call(handler, { method: "GET", headers: { authorization: "Bearer long-secret" } });
  assert.deepEqual(ok.json, { signups: 1, guardCallsToday: 0, durableStore: true });

  const noKey = stats({ store, env: {} });
  assert.equal((await call(noKey, { method: "GET", headers: { authorization: "Bearer " } })).status, 401);
});

test("the Upstash store sends the right commands", async () => {
  const sent = [];
  const fetchImpl = async (url, init) => {
    sent.push({ url, auth: init.headers.authorization, commands: JSON.parse(init.body) });
    return new Response(JSON.stringify(JSON.parse(init.body).map(() => ({ result: 1 }))), { status: 200 });
  };
  const store = createStore({ KV_REST_API_URL: "https://kv.example/", KV_REST_API_TOKEN: "tok" }, fetchImpl);
  assert.equal(store.durable, true);

  assert.equal(await store.hit("k", 60), 1);
  assert.equal(await store.addToSet("s", "m"), true);
  await store.saveHash("h", { a: 1, b: "x" });

  assert.equal(sent[0].url, "https://kv.example/pipeline");
  assert.equal(sent[0].auth, "Bearer tok");
  assert.deepEqual(sent[0].commands, [["INCR", "k"], ["EXPIRE", "k", 60, "NX"]]);
  assert.deepEqual(sent[1].commands, [["SADD", "s", "m"]]);
  assert.deepEqual(sent[2].commands, [["HSET", "h", "a", "1", "b", "x"]]);

  const failing = createStore({ KV_REST_API_URL: "https://kv.example", KV_REST_API_TOKEN: "tok" }, async () => new Response("", { status: 500 }));
  await assert.rejects(failing.hit("k", 60));
});

test("memory counters expire", async () => {
  let now = 0;
  const store = memoryStore(() => now);
  assert.equal(await store.hit("k", 10), 1);
  assert.equal(await store.hit("k", 10), 2);
  now = 10_001;
  assert.equal(await store.count("k"), 0);
  assert.equal(await store.hit("k", 10), 1);
});
