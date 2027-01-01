/**
 * A very small key-value store: counters with expiry, one set, one hash per signup.
 *
 * In production it talks to Upstash Redis over its REST API (the "Upstash for Redis"
 * integration on Vercel sets the two KV_REST_API_* variables). With no variables set
 * it falls back to memory, which is fine for local work and tests but forgets everything
 * on restart: `durable` tells the caller which one it got.
 */
export function createStore(env = process.env, fetchImpl = fetch) {
  const useKV = env.KV_REST_API_URL && env.KV_REST_API_TOKEN;
  const url = useKV ? env.KV_REST_API_URL : env.UPSTASH_REDIS_REST_URL;
  const token = useKV ? env.KV_REST_API_TOKEN : env.UPSTASH_REDIS_REST_TOKEN;
  return url && token ? upstashStore(url.replace(/\/$/, ""), token, fetchImpl) : memoryStore();
}

function upstashStore(url, token, fetchImpl) {
  async function pipeline(commands) {
    const response = await fetchImpl(`${url}/pipeline`, {
      method: "POST",
      signal: AbortSignal.timeout(8_000),
      headers: { authorization: `Bearer ${token}`, "content-type": "application/json" },
      body: JSON.stringify(commands),
    });
    if (!response.ok) throw new Error(`store answered ${response.status}`);
    const results = await response.json();
    if (!Array.isArray(results) || results.length !== commands.length ||
        results.some(row => !row || row.error || !Object.hasOwn(row, "result"))) {
      throw new Error("Invalid Redis pipeline response");
    }
    return results.map((r) => r.result);
  }

  return {
    durable: true,
    /** Adds one to a counter that disappears [ttlSeconds] after its first hit. Returns the new count. */
    async hit(key, ttlSeconds) {
      const [count] = await pipeline([
        ["INCR", key],
        ["EXPIRE", key, ttlSeconds, "NX"],
      ]);
      if (!Number.isSafeInteger(count) || count < 1) throw new Error("Invalid counter");
      return count;
    },
    async count(key) {
      const [value] = await pipeline([["GET", key]]);
      return Number(value) || 0;
    },
    /** Returns true when the member was not in the set before. */
    async addToSet(key, member) {
      const [added] = await pipeline([["SADD", key, member]]);
      return added === 1;
    },
    async setSize(key) {
      const [size] = await pipeline([["SCARD", key]]);
      return size;
    },
    async saveHash(key, fields) {
      await pipeline([["HSET", key, ...Object.entries(fields).flat().map(String)]]);
    },
  };
}

export function memoryStore(now = () => Date.now()) {
  const counters = new Map();
  const sets = new Map();
  const hashes = new Map();

  return {
    durable: false,
    async hit(key, ttlSeconds) {
      const entry = counters.get(key);
      if (!entry || entry.expiresAt <= now()) {
        counters.set(key, { count: 1, expiresAt: now() + ttlSeconds * 1000 });
        return 1;
      }
      entry.count += 1;
      return entry.count;
    },
    async count(key) {
      const entry = counters.get(key);
      return entry && entry.expiresAt > now() ? entry.count : 0;
    },
    async addToSet(key, member) {
      const set = sets.get(key) ?? sets.set(key, new Set()).get(key);
      const isNew = !set.has(member);
      set.add(member);
      return isNew;
    },
    async setSize(key) {
      return sets.get(key)?.size ?? 0;
    },
    async saveHash(key, fields) {
      hashes.set(key, { ...hashes.get(key), ...fields });
    },
    /** Test helper. */
    hash: (key) => hashes.get(key),
  };
}
