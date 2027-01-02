import assert from "node:assert/strict";
import test from "node:test";
import { createStore } from "../lib/store.js";

test("Keep Redis URLs and credentials from the same provider", async () => {
  const env = { KV_REST_API_URL: "https://kv.example", UPSTASH_REDIS_REST_TOKEN: "test" };
  assert.equal(createStore(env).durable, false);
  env.UPSTASH_REDIS_REST_URL = "https://redis.example";
  const store = createStore(env, async url => {
    assert.equal(url, "https://redis.example/pipeline");
    return Response.json([{ result: 3 }]);
  });
  assert.equal(await store.setSize("key"), 3);
});
