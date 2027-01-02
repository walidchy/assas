import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import { GRADES, advanceQuiz, answerQuiz, arithmetic, isDone, isRight, nextQuestion, seeded, startQuiz } from "../public/try/rules.js";
import { collect, to } from "../tools/questions.mjs";

const bank = JSON.parse(await readFile(to, "utf8"));
const number = (text) => Number(text.replace("x = ", "").replace("−", "-"));

/** Works the question out again, from nothing but what the child reads. */
function solve(prompt) {
  let m;
  const n = "[−]?\\d+";
  if ((m = /^√(\d+) = \?$/.exec(prompt))) return Math.sqrt(m[1]);
  if ((m = /^(\d+)([²³⁴⁵]) = \?$/.exec(prompt))) return m[1] ** ("²³⁴⁵".indexOf(m[2]) + 2);
  if ((m = /^(\d+)% × (\d+) = \?$/.exec(prompt))) return (m[1] * m[2]) / 100;
  if ((m = /^\(−(\d+)\) \+ (\d+) = \?$/.exec(prompt))) return m[2] - m[1];
  if ((m = new RegExp(`^x \\+ (\\d+) = (${n})$`).exec(prompt))) return number(m[2]) - m[1];
  if ((m = new RegExp(`^(\\d+)x(?: \\+ (\\d+))? = (${n})$`).exec(prompt))) return (number(m[3]) - (m[2] ?? 0)) / m[1];
  if ((m = /^(\d+) ([+−×÷]) (\d+) = \?$/.exec(prompt))) {
    const [a, b] = [+m[1], +m[3]];
    return { "+": a + b, "−": a - b, "×": a * b, "÷": a / b }[m[2]];
  }
  throw new Error("unknown kind of question: " + prompt);
}

test("every arithmetic question is right and offers four different answers", () => {
  for (const grade of GRADES) for (let seed = 0; seed < 700; seed++) {
    const q = arithmetic(grade, seeded(seed));
    assert.equal(new Set(q.choices).size, 4, JSON.stringify(q));
    assert.ok(q.choices.includes(q.answer), JSON.stringify(q));
    assert.equal(number(q.answer), solve(q.prompt), JSON.stringify(q));
  }
});

test("the page has the app's own questions, as they are now", async () => {
  assert.equal(await readFile(to, "utf8"), await collect(), "run: node tools/questions.mjs");
});

test("both kinds come up, and a recent question does not", () => {
  const random = seeded(3);
  const seen = Array.from({ length: 200 }, () => nextQuestion("P4", bank, [], random));
  assert.ok(seen.some((q) => q.subject === "MATH") && seen.some((q) => q.subject === "ARABIC"));
  const all = bank.P4.map((item) => item.id);
  for (let i = 0; i < 100; i++) assert.ok(!all.includes(nextQuestion("P4", bank, all, random).id));
});

test("a miss does not count and comes back after the next question", () => {
  const [a, b, c] = [1, 2, 3].map((n) => ({ id: `q${n}`, answer: "yes", choices: ["yes", "no"] }));
  let quiz = answerQuiz(startQuiz(2, a), "no");
  assert.deepEqual([quiz.correct, isRight(quiz)], [0, false]);
  assert.equal(answerQuiz(quiz, "yes"), quiz, "one answer a question");
  quiz = advanceQuiz(quiz, () => b);
  assert.equal(quiz.current, b);
  quiz = advanceQuiz(answerQuiz(quiz, "yes"), () => c);
  assert.equal(quiz.current, a, "the missed one is due");
  quiz = answerQuiz(quiz, "yes");
  assert.ok(isDone(quiz));
});
