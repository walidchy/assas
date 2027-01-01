import assert from "node:assert/strict";
import test from "node:test";
import { call } from "./helpers.js";
import { createHandler } from "../api/stats.js";

test("Read independent dashboard counters concurrently", async () => {
  const started = [];
  let release;
  const store = {
    setSize() { started.push("size"); return new Promise(resolve => { release = resolve; }); },
    count() { started.push("count"); return 4; },
    durable: true,
  };
  const handler = createHandler({ store, env: { ASSAS_ADMIN_KEY: "test" } });
  const result = call(handler, { method: "GET", headers: { authorization: "Bearer test" } });
  assert.deepEqual(started, ["size", "count"]);
  release(7);
  assert.deepEqual((await result).json, { signups: 7, guardCallsToday: 4, durableStore: true });
});
