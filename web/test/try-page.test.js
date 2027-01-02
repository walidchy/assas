import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import { LANGS, WORDS, fill } from "../public/try/words.js";

const html = await readFile(new URL("../public/try/index.html", import.meta.url), "utf8");

/** The shape of a dictionary: every key, and how long its lists are. */
const shape = (value) =>
  Array.isArray(value) ? value.map(shape) : typeof value === "object" ? Object.fromEntries(Object.keys(value).sort().map((k) => [k, shape(value[k])])) : "text";

test("the three languages say the same things", () => {
  assert.deepEqual(Object.keys(WORDS), Object.keys(LANGS));
  for (const lang of Object.keys(WORDS)) assert.deepEqual(shape(WORDS[lang]), shape(WORDS.ar), lang);
});

test("a sentence has the same blanks in every language", () => {
  const blanks = (text) => [...text.matchAll(/\{(\w+)\}/g)].map((m) => m[1]).sort();
  for (const [key, text] of Object.entries(WORDS.ar)) {
    if (typeof text !== "string") continue;
    for (const lang of ["fr", "en"]) assert.deepEqual(blanks(WORDS[lang][key]), blanks(text), `${lang}.${key}`);
  }
  assert.equal(fill("Question {n} of {total}", { n: 2, total: 3 }), "Question 2 of 3");
});

test("every marked element has its words, and the page is written in Darija", () => {
  for (const [, key] of html.matchAll(/data-(?:t|label)="(\w+)"/g)) assert.equal(typeof WORDS.ar[key], "string", key);
  for (const [, key, text] of html.matchAll(/data-t="(\w+)">([^<]+)</g)) assert.equal(text, WORDS.ar[key], key);
});
