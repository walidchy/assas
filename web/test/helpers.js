/** Calls an API route the way Vercel does, and returns what it answered. */
export async function call(handler, { method = "POST", body, headers = {}, ip = "9.9.9.9" } = {}) {
  const req = {
    method,
    body,
    headers: { host: "assas.test", "x-forwarded-for": ip, ...headers },
    socket: {},
  };
  const res = {
    statusCode: 200,
    headers: {},
    setHeader(name, value) { this.headers[name.toLowerCase()] = value; },
    end(text) { this.text = text; },
  };
  await handler(req, res);
  return { status: res.statusCode, headers: res.headers, json: res.text ? JSON.parse(res.text) : undefined };
}

/** A fake Anthropic response carrying [verdict] as the model's text. */
export function modelSays(verdict) {
  const text = typeof verdict === "string" ? verdict : JSON.stringify(verdict);
  return new Response(JSON.stringify({ content: [{ type: "text", text }] }), { status: 200 });
}
