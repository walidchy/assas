import { BadRequest, DEFAULT_MODEL, judge, parseTurn } from "../lib/guard.js";
import { bodyOf, clientIp, isForeignOrigin, json, utcDay } from "../lib/http.js";
import { createStore } from "../lib/store.js";

const HOUR = 3600;

/**
 * POST /api/guard — one line said to the guard, one answer back.
 *
 * Every call costs a little money, so two counters stand in front of the model:
 * a per-visitor one (ASSAS_IP_HOURLY, default 40 an hour) and a global one for the
 * whole day (ASSAS_DAILY_CAP, default 2000). When either is full the guard is "tired".
 */
export function createHandler({ store, env = process.env, fetchImpl = fetch, now = () => new Date() }) {
  const ipHourly = Number(env.ASSAS_IP_HOURLY) || 40;
  const dailyCap = Number(env.ASSAS_DAILY_CAP) || 2000;

  return async function handler(req, res) {
    if (req.method !== "POST") {
      res.setHeader("allow", "POST");
      return json(res, 405, { error: "method_not_allowed" });
    }
    if (isForeignOrigin(req)) return json(res, 403, { error: "forbidden" });
    if (!env.ANTHROPIC_API_KEY) return json(res, 503, { error: "not_configured" });

    let turn;
    try {
      turn = parseTurn(bodyOf(req));
    } catch (error) {
      if (error instanceof BadRequest) return json(res, 400, { error: error.message });
      throw error;
    }

    const date = now();
    try {
      const hourBucket = Math.floor(date.getTime() / (HOUR * 1000));
      const mine = await store.hit(`assas:rl:guard:${clientIp(req)}:${hourBucket}`, HOUR);
      const limited = seconds => {
        const remaining = seconds - Math.floor(date.getTime() / 1000) % seconds;
        res.setHeader("retry-after", String(remaining));
        return json(res, 429, { error: "rate_limited" });
      };
      if (mine > ipHourly) return limited(HOUR);

      const today = await store.hit(`assas:guard:day:${utcDay(date)}`, 48 * HOUR);
      if (today > dailyCap) return limited(24 * HOUR);
    } catch (error) {
      // If the counters are down, the budget is unprotected: better a tired guard than a surprise bill.
      console.error("guard: store unavailable", error);
      return json(res, 503, { error: "unavailable" });
    }

    try {
      const verdict = await judge(turn, {
        apiKey: env.ANTHROPIC_API_KEY,
        model: env.ASSAS_MODEL || DEFAULT_MODEL,
        fetchImpl,
      });
      return json(res, 200, verdict);
    } catch (error) {
      console.error("guard: model call failed", error);
      const status = [429, 503].includes(error.status) ? error.status : 502;
      return json(res, status, { error: status === 429 ? "rate_limited" : "upstream" });
    }
  };
}

export default createHandler({ store: createStore() });
