import assert from "node:assert/strict";
import test from "node:test";
import { call } from "./helpers.js";
import { createHandler } from "../api/signup.js";

test("Expose signup retry time using a single request timestamp", async () => {
  const now = () => new Date("2026-12-31T23:59:58.990Z");
  const store = { durable: true, hit: async () => 9 };
  const res = await call(createHandler({ store, now }), { body: { phone: "0612345678", consent: true } });
  assert.equal(res.status, 429);
  assert.equal(res.headers["retry-after"], "2");
});
