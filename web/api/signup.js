import { bodyOf, clientIp, isForeignOrigin, json } from "../lib/http.js";
import { normalizePhone } from "../lib/phone.js";
import { createStore } from "../lib/store.js";

const HOUR = 3600;
const GRADES = ["P1", "P2", "P3", "P4", "P5", "P6", "C1", "C2", "C3"];
const LANGS = ["ar", "fr"];
export const SIGNUPS_KEY = "assas:signups";

/**
 * POST /api/signup — a parent leaves a phone number to hear about the app.
 *
 * Only what the form shows is kept: the number, the child's class if given, the page
 * language and the time. Nothing is saved without the consent box ticked.
 */
export function createHandler({ store, env = process.env, now = () => new Date() }) {
  return async function handler(req, res) {
    if (req.method !== "POST") {
      res.setHeader("allow", "POST");
      return json(res, 405, { error: "method_not_allowed" });
    }
    if (isForeignOrigin(req)) return json(res, 403, { error: "forbidden" });
    // A store that forgets on restart would lose parents' numbers: refuse rather than pretend.
    if (!store.durable && env.ASSAS_ALLOW_MEMORY_STORE !== "1") {
      return json(res, 503, { error: "not_configured" });
    }

    const body = bodyOf(req);
    if (!body) return json(res, 400, { error: "invalid_body" });
    if (body.consent !== true) return json(res, 400, { error: "consent_required" });

    const phone = normalizePhone(body.phone);
    if (!phone) return json(res, 400, { error: "invalid_phone" });

    try {
      const date = now();
      const seconds = Math.floor(date.getTime() / 1000);
      const hourBucket = Math.floor(seconds / HOUR);
      const tries = await store.hit(`assas:rl:signup:${clientIp(req)}:${hourBucket}`, HOUR);
      if (tries > 8) {
        res.setHeader("retry-after", String(HOUR - seconds % HOUR));
        return json(res, 429, { error: "rate_limited" });
      }

      const isNew = await store.addToSet(SIGNUPS_KEY, phone);
      await store.saveHash(`assas:signup:${phone}`, {
        at: date.toISOString(),
        grade: GRADES.includes(body.grade) ? body.grade : "",
        lang: LANGS.includes(body.lang) ? body.lang : "ar",
      });
      return json(res, 200, { ok: true, already: !isNew });
    } catch {
      console.error("signup: store failed");
      return json(res, 503, { error: "unavailable" });
    }
  };
}

export default createHandler({ store: createStore() });
