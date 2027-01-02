import assert from "node:assert/strict";
import test from "node:test";
import { parseTurn } from "../lib/guard.js";

test("Avoid splitting emoji at guard message limits", async () => {
  const prefix = "a".repeat(159);
  const turn = parseTurn({ door: 0, line: prefix + "🙂" });
  assert.equal(turn.line, prefix);
  assert.equal(parseTurn({ door: 0, line: "🙂" }).line, "🙂");
});
