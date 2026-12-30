import { timingSafeEqual } from "node:crypto";
import { json, utcDay } from "../lib/http.js";
import { createStore } from "../lib/store.js";
import { SIGNUPS_KEY } from "./signup.js";

function sameKey(given, expected) {
  const a = Buffer.from(given);
  const b = Buffer.from(expected);
  return a.length === b.length && timingSafeEqual(a, b);
}

/**
 * GET /api/stats — how many parents signed up and how many guard calls were made today.
 * For the owner only: send `Authorization: Bearer <ASSAS_ADMIN_KEY>`.
 */
export function createHandler({ store, env = process.env, now = () => new Date() }) {
  return async function handler(req, res) {
    if (req.method !== "GET") {
      res.setHeader("allow", "GET");
      return json(res, 405, { error: "method_not_allowed" });
    }
    const expected = env.ASSAS_ADMIN_KEY;
    const given = /^Bearer (.+)$/.exec(req.headers.authorization ?? "")?.[1];
    if (!expected || !given || !sameKey(given, expected)) return json(res, 401, { error: "unauthorized" });

    try {
      return json(res, 200, {
        signups: await store.setSize(SIGNUPS_KEY),
        guardCallsToday: await store.count(`assas:guard:day:${utcDay(now())}`),
        durableStore: store.durable,
      });
    } catch (error) {
      console.error("stats: store failed", error);
      return json(res, 503, { error: "unavailable" });
    }
  };
}

export default createHandler({ store: createStore() });
