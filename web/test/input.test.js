import test from "node:test";
import assert from "node:assert/strict";
import { normalizePhone } from "../lib/phone.js";

test("mixed digits and bidi marks normalize before deduplication", () => {
  assert.equal(normalizePhone("‎+۲۱۲ ٦١٢٣٤٥٦٧٨"), "+212612345678");
  assert.equal(normalizePhone(" ".repeat(65) + "0612345678"), null);
});
