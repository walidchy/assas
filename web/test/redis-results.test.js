import assert from "node:assert/strict";
import test from "node:test";
import { createStore } from "../lib/store.js";

test("Reject incomplete Redis pipelines and invalid quota counts", async () => {
  const env = { KV_REST_API_URL: "https://kv.example", KV_REST_API_TOKEN: "test" };
  for (const rows of [[], [{ result: 1 }], [{ result: null }, { result: 1 }], [{ error: "failed" }, {}]]) {
    const store = createStore(env, async () => Response.json(rows));
    await assert.rejects(store.hit("key", 60));
  }
});
