/** Small helpers shared by the three API routes. */

export function clientIp(req) {
  const forwarded = req.headers["x-forwarded-for"];
  const first = (Array.isArray(forwarded) ? forwarded[0] : forwarded)?.split(",")[0]?.trim();
  return first || req.socket?.remoteAddress || "unknown";
}

/** Today's date in UTC, used to name the daily counters. */
export const utcDay = (date = new Date()) => date.toISOString().slice(0, 10);

/**
 * Browsers send an Origin header with every POST. If it names another site, the call
 * did not come from our own pages, so it is refused. Tools without an Origin still pass:
 * the rate limits are what protects the budget.
 */
export function isForeignOrigin(req) {
  const origin = req.headers.origin;
  if (!origin) return false;
  try {
    return new URL(origin).host !== req.headers.host;
  } catch {
    return true;
  }
}

export function json(res, status, body) {
  res.statusCode = status;
  res.setHeader("content-type", "application/json; charset=utf-8");
  res.setHeader("cache-control", "no-store");
  res.end(JSON.stringify(body));
}

/** Vercel parses JSON bodies for us; the local dev server and tests hand over a string or an object. */
export function bodyOf(req) {
  const record = value => value && typeof value === "object" && !Array.isArray(value) ? value : null;
  if (typeof req.body === "object") return record(req.body);
  if (typeof req.body === "string" && req.body) {
    try {
      return record(JSON.parse(req.body));
    } catch {
      return null;
    }
  }
  return null;
}
