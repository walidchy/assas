import assert from "node:assert/strict";
import test from "node:test";
import { parseTurn, readVerdict } from "../lib/guard.js";

test("Keep care replies separate from game wins at high trust", async () => {
  const turn = parseTurn({ door: 0, line: "hello", trust: 98 });
  const result = readVerdict(JSON.stringify({ reply: "ok", mood: "care", opens: true, delta: 10 }), turn);
  assert.equal(result.opens, false);
  assert.equal(result.delta, 0);
});
