// Copies the app's questions into one file for the page that lets parents try the guard.
//   node tools/questions.mjs          writes public/try/questions.json
import { readdir, readFile, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";

const from = new URL("../../content/assets/questions/", import.meta.url);
export const to = new URL("../public/try/questions.json", import.meta.url);

export async function collect() {
  const bank = {};
  for (const name of (await readdir(from)).filter((n) => n.endsWith(".json")).sort()) {
    const { grade, items } = JSON.parse(await readFile(new URL(name, from), "utf8"));
    bank[grade] = items;
  }
  return JSON.stringify(bank) + "\n";
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  await writeFile(to, await collect());
  console.log("public/try/questions.json is up to date");
}
