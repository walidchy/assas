import assert from "node:assert/strict";
import test from "node:test";
import { call } from "./helpers.js";
import { createHandler } from "../api/guard.js";

test("Report the correct retry delay for hourly and daily guard limits", async () => {
  const now = () => new Date("2026-12-31T22:59:55Z");
  const env = { ANTHROPIC_API_KEY: "test", ASSAS_IP_HOURLY: 1, ASSAS_DAILY_CAP: 1 };
  for (const [hourly, delay] of [[true, "5"], [false, "3605"]]) {
    const store = { hit: async key => hourly || key.includes(":day:") ? 2 : 1 };
    const res = await call(createHandler({ store, env, now }), { body: { door: 0, line: "hello" } });
    assert.equal(res.status, 429);
    assert.equal(res.headers["retry-after"], delay);
  }
});
