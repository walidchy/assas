// Local stand-in for Vercel: serves public/ and runs the three API routes.
//   node dev-server.js            real guard (needs ANTHROPIC_API_KEY)
//   ASSAS_FAKE_GUARD=1 node dev-server.js   canned guard, no key, no cost
import { createServer } from "node:http";
import { readFile } from "node:fs/promises";
import { extname, join, normalize } from "node:path";
import { fileURLToPath } from "node:url";
import { createHandler as guardHandler } from "./api/guard.js";
import { createHandler as signupHandler } from "./api/signup.js";
import { createHandler as statsHandler } from "./api/stats.js";
import { memoryStore, createStore } from "./lib/store.js";

const root = join(fileURLToPath(new URL(".", import.meta.url)), "public");
const port = Number(process.env.PORT) || 3000;
const fake = process.env.ASSAS_FAKE_GUARD === "1";

const env = { ASSAS_ALLOW_MEMORY_STORE: "1", ...process.env };
if (fake) env.ANTHROPIC_API_KEY ||= "fake";
const durable = createStore(env);
const store = durable.durable ? durable : memoryStore();

/** Answers like the model would, so the whole game can be played offline. */
const fakeFetch = async (_url, init) => {
  const sent = JSON.parse(init.body).messages[0].content;
  const trust = Number(/opening: (\d+) out of 100/.exec(sent)?.[1] ?? 0);
  const delta = 22;
  const verdict = {
    reply: trust + delta >= 100 ? "واخا، غلبتيني بهاد الهضرة. دوز، وسد الباب موراك." : "هضرتك زوينة، ولكن الباب باقي مسدود. زيد قنعني.",
    delta,
    opens: trust + delta >= 100,
    mood: trust + delta >= 100 ? "laugh" : "think",
  };
  return new Response(JSON.stringify({ content: [{ type: "text", text: JSON.stringify(verdict) }] }), { status: 200 });
};

const routes = {
  "/api/guard": guardHandler({ store, env, fetchImpl: fake ? fakeFetch : fetch }),
  "/api/signup": signupHandler({ store, env }),
  "/api/stats": statsHandler({ store, env }),
};

const TYPES = { ".html": "text/html; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".css": "text/css; charset=utf-8", ".svg": "image/svg+xml", ".png": "image/png", ".ico": "image/x-icon", ".json": "application/json; charset=utf-8", ".woff2": "font/woff2" };

async function readBody(req) {
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  return Buffer.concat(chunks).toString("utf8");
}

createServer(async (req, res) => {
  const path = new URL(req.url, "http://localhost").pathname;
  try {
    if (routes[path]) {
      req.body = req.method === "POST" ? await readBody(req) : undefined;
      return await routes[path](req, res);
    }
    // Same clean URLs as vercel.json: /game → game/index.html, /privacy → privacy.html
    const clean = normalize(path).replace(/^(\.\.[/\\])+/, "");
    const candidates = extname(clean) ? [clean] : [join(clean, "index.html"), clean + ".html"];
    for (const candidate of candidates) {
      try {
        const data = await readFile(join(root, candidate));
        res.writeHead(200, { "content-type": TYPES[extname(candidate)] ?? "application/octet-stream" });
        return res.end(data);
      } catch {}
    }
    res.writeHead(404, { "content-type": "text/plain" }).end("not found");
  } catch (error) {
    console.error(error);
    res.writeHead(500, { "content-type": "text/plain" }).end("server error");
  }
}).listen(port, () => console.log(`Assas web on http://localhost:${port}${fake ? " (fake guard)" : ""}`));
