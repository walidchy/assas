// Run by Vercel before it publishes: a picture for shared links needs its whole address, and only
// the host knows the address of the site. Without one (a local run) the pages stay as they are.
import { readFile, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";

export const PAGES = ["index.html", "game/index.html", "try/index.html"];

export const withHost = (html, host) => html.replaceAll('content="/share.png"', `content="https://${host}/share.png"`);

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const host = process.env.VERCEL_PROJECT_PRODUCTION_URL;
  for (const page of host ? PAGES : []) {
    const file = new URL(`../public/${page}`, import.meta.url);
    await writeFile(file, withHost(await readFile(file, "utf8"), host));
  }
  console.log(host ? `Shared links show https://${host}/share.png` : "No address known, nothing to do");
}
