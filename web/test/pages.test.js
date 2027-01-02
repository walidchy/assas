import assert from "node:assert/strict";
import { readdir, readFile } from "node:fs/promises";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { test } from "node:test";

const root = fileURLToPath(new URL("../public/", import.meta.url));

async function pages(dir = root) {
  const found = [];
  for (const entry of await readdir(dir, { withFileTypes: true })) {
    const path = join(dir, entry.name);
    if (entry.isDirectory()) found.push(...(await pages(path)));
    else if (entry.name.endsWith(".html")) found.push(path);
  }
  return found;
}

test("no page loads anything from another host", async () => {
  for (const page of await pages()) {
    const html = await readFile(page, "utf8");
    for (const [tag] of html.matchAll(/<(?:link|script|img|iframe|source)\b[^>]*>/g)) {
      if (/rel="(?:canonical|alternate)"/.test(tag)) continue;
      assert.doesNotMatch(tag, /(?:href|src)="(?:https?:)?\/\//, `${page}: ${tag}`);
    }
  }
});
