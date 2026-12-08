import type { QueryCtx, MutationCtx } from "./_generated/server"
import type { Id } from "./_generated/dataModel"

export type Plan = {
  id: string
  title: string
  days: number // 0 = lifetime
  stars: number
  ton: number
}

// Placeholder prices: change them in the admin panel (Settings).
export const DEFAULTS: Record<string, string> = {
  ownerUsername: "ycoou",
  freeLimit: "30",
  premiumLimit: "50",
  paymentsEnabled: "true",
  tonWallet: "",
  announcement: "",
  maintenance: "",
  minVersion: "",
  plans: JSON.stringify([
    { id: "month", title: "1 месяц", days: 30, stars: 250, ton: 1 },
    { id: "year", title: "1 год", days: 365, stars: 2000, ton: 8 },
    { id: "forever", title: "Навсегда", days: 0, stars: 5000, ton: 20 },
  ] satisfies Plan[]),
}

const enc = new TextEncoder()

function toHex(buf: ArrayBuffer): string {
  return Array.from(new Uint8Array(buf))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("")
}

export async function sha256hex(s: string): Promise<string> {
  return toHex(await crypto.subtle.digest("SHA-256", enc.encode(s)))
}

export function randomHex(bytes: number): string {
  const a = new Uint8Array(bytes)
  crypto.getRandomValues(a)
  return toHex(a.buffer)
}

// Salted, iterated SHA-256 (digest-only, works in the default Convex runtime).
export async function hashPassword(password: string, salt: string): Promise<string> {
  let h = enc.encode(salt + ":" + password)
  for (let i = 0; i < 20000; i++) {
    h = new Uint8Array(await crypto.subtle.digest("SHA-256", h))
  }
  return toHex(h.buffer as ArrayBuffer)
}

export function safeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false
  let diff = 0
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i)
  return diff === 0
}

export async function isAdmin(
  ctx: { db: QueryCtx["db"] },
  token: string,
): Promise<boolean> {
  if (!token) return false
  const hash = await sha256hex(token)
  const s = await ctx.db
    .query("sessions")
    .withIndex("by_hash", (q) => q.eq("tokenHash", hash))
    .unique()
  return !!s && s.expires > Date.now()
}

export async function requireAdmin(
  ctx: { db: QueryCtx["db"] },
  token: string,
): Promise<void> {
  if (!(await isAdmin(ctx, token))) throw new Error("unauthorized")
}

export async function loadSettings(ctx: { db: QueryCtx["db"] }) {
  const rows = await ctx.db.query("settings").collect()
  const out: Record<string, string> = { ...DEFAULTS }
  for (const r of rows) out[r.key] = r.value
  return out
}

export function parsePlans(raw: string): Plan[] {
  try {
    const arr = JSON.parse(raw)
    return Array.isArray(arr) ? (arr as Plan[]) : []
  } catch {
    return []
  }
}

export function isPremiumActive(premiumUntil: number): boolean {
  return premiumUntil === -1 || premiumUntil > Math.floor(Date.now() / 1000)
}

export function extendPremium(current: number, days: number): number {
  if (current === -1 || days === 0) return -1
  const now = Math.floor(Date.now() / 1000)
  return Math.max(now, current) + days * 86400
}

export async function markPaid(
  ctx: MutationCtx,
  id: Id<"payments">,
  txRef?: string,
) {
  const p = await ctx.db.get(id)
  if (!p || p.status === "paid") return
  const settings = await loadSettings(ctx)
  const plan = parsePlans(settings.plans).find((x) => x.id === p.plan)
  const days = plan ? plan.days : 30
  await ctx.db.patch(id, {
    status: "paid",
    paidAt: Date.now(),
    ...(txRef ? { txRef } : {}),
  })
  const client = await ctx.db
    .query("clients")
    .withIndex("by_tg", (q) => q.eq("tgUserId", p.tgUserId))
    .unique()
  if (client) {
    await ctx.db.patch(client._id, {
      premiumUntil: extendPremium(client.premiumUntil, days),
    })
  } else {
    const now = Date.now()
    await ctx.db.insert("clients", {
      tgUserId: p.tgUserId,
      accountIds: [],
      accountCount: 0,
      firstSeen: now,
      lastSeen: now,
      premiumUntil: extendPremium(0, days),
      banned: false,
    })
  }
}

export async function tgCall(
  botToken: string,
  method: string,
  body: Record<string, unknown>,
) {
  if (!botToken) throw new Error("bot_not_connected")
  const res = await fetch(`https://api.telegram.org/bot${botToken}/${method}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  })
  const data = (await res.json()) as {
    ok: boolean
    result?: unknown
    description?: string
  }
  if (!data.ok) throw new Error(data.description ?? "telegram error")
  return data.result
}
