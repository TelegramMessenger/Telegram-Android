import { v } from "convex/values"
import { internal } from "./_generated/api"
import {
  action,
  internalMutation,
  internalQuery,
  mutation,
  query,
} from "./_generated/server"
import type { MutationCtx } from "./_generated/server"
import {
  DEFAULTS,
  extendPremium,
  hashPassword,
  isAdmin,
  isPremiumActive,
  loadSettings,
  markPaid,
  parsePlans,
  randomHex,
  requireAdmin,
  safeEqual,
  sha256hex,
  tgCall,
} from "./lib"

const SESSION_MS = 7 * 24 * 3600 * 1000

async function newSession(ctx: MutationCtx) {
  const token = randomHex(24)
  await ctx.db.insert("sessions", {
    tokenHash: await sha256hex(token),
    expires: Date.now() + SESSION_MS,
  })
  return { ok: true as const, token }
}

// ---------- authentication ----------

export const status = query({
  args: {},
  handler: async (ctx) => ({ hasPassword: !!(await ctx.db.query("admin").first()) }),
})

export const check = query({
  args: { token: v.string() },
  handler: async (ctx, { token }) => isAdmin(ctx, token),
})

export const checkInternal = internalQuery({
  args: { token: v.string() },
  handler: async (ctx, { token }) => isAdmin(ctx, token),
})

// First run: whoever opens the panel first sets the password.
export const setupPassword = mutation({
  args: { password: v.string() },
  handler: async (ctx, { password }) => {
    if (password.length < 8) return { ok: false as const, error: "short" }
    if (await ctx.db.query("admin").first()) {
      return { ok: false as const, error: "already_set" }
    }
    const salt = randomHex(16)
    await ctx.db.insert("admin", {
      salt,
      passwordHash: await hashPassword(password, salt),
      failCount: 0,
      lockUntil: 0,
    })
    return await newSession(ctx)
  },
})

export const login = mutation({
  args: { password: v.string() },
  handler: async (ctx, { password }) => {
    const a = await ctx.db.query("admin").first()
    if (!a) return { ok: false as const, error: "not_setup" }
    if (a.lockUntil > Date.now()) {
      return { ok: false as const, error: "locked", lockUntil: a.lockUntil }
    }
    const hash = await hashPassword(password, a.salt)
    if (!safeEqual(hash, a.passwordHash)) {
      const fails = a.failCount + 1
      await ctx.db.patch(a._id, {
        failCount: fails >= 5 ? 0 : fails,
        lockUntil: fails >= 5 ? Date.now() + 5 * 60 * 1000 : 0,
      })
      return { ok: false as const, error: "wrong" }
    }
    await ctx.db.patch(a._id, { failCount: 0, lockUntil: 0 })
    return await newSession(ctx)
  },
})

export const logout = mutation({
  args: { token: v.string() },
  handler: async (ctx, { token }) => {
    const hash = await sha256hex(token)
    const s = await ctx.db
      .query("sessions")
      .withIndex("by_hash", (q) => q.eq("tokenHash", hash))
      .unique()
    if (s) await ctx.db.delete(s._id)
  },
})

export const changePassword = mutation({
  args: { token: v.string(), password: v.string() },
  handler: async (ctx, { token, password }) => {
    await requireAdmin(ctx, token)
    if (password.length < 8) return { ok: false as const, error: "short" }
    const a = await ctx.db.query("admin").first()
    if (!a) return { ok: false as const, error: "not_setup" }
    const salt = randomHex(16)
    await ctx.db.patch(a._id, {
      salt,
      passwordHash: await hashPassword(password, salt),
      failCount: 0,
      lockUntil: 0,
    })
    // sign out everywhere, then start a fresh session
    for (const s of await ctx.db.query("sessions").collect()) {
      await ctx.db.delete(s._id)
    }
    return await newSession(ctx)
  },
})

// ---------- statistics, users, payments ----------

export const stats = query({
  args: { token: v.string() },
  handler: async (ctx, { token }) => {
    await requireAdmin(ctx, token)
    const clients = await ctx.db.query("clients").collect()
    const payments = await ctx.db.query("payments").collect()
    const day = Date.now() - 24 * 3600 * 1000
    const week = Date.now() - 7 * 24 * 3600 * 1000
    const paid = payments.filter((p) => p.status === "paid")
    return {
      totalClients: clients.length,
      active24h: clients.filter((c) => c.lastSeen > day).length,
      active7d: clients.filter((c) => c.lastSeen > week).length,
      premiumClients: clients.filter((c) => isPremiumActive(c.premiumUntil)).length,
      bannedClients: clients.filter((c) => c.banned).length,
      totalAccounts: clients.reduce((s, c) => s + c.accountCount, 0),
      pendingPayments: payments.filter((p) => p.status === "pending").length,
      paidPayments: paid.length,
      starsRevenue: paid
        .filter((p) => p.method === "stars")
        .reduce((s, p) => s + p.amount, 0),
      tonRevenue: paid
        .filter((p) => p.method === "gram")
        .reduce((s, p) => s + p.amount, 0),
    }
  },
})

export const listClients = query({
  args: { token: v.string(), search: v.optional(v.string()) },
  handler: async (ctx, { token, search }) => {
    await requireAdmin(ctx, token)
    const rows = await ctx.db
      .query("clients")
      .withIndex("by_lastSeen")
      .order("desc")
      .take(500)
    const q = (search ?? "").trim().toLowerCase()
    const filtered = q
      ? rows.filter(
          (c) =>
            String(c.tgUserId).includes(q) ||
            (c.username ?? "").toLowerCase().includes(q) ||
            (c.firstName ?? "").toLowerCase().includes(q),
        )
      : rows
    return filtered.map((c) => ({
      ...c,
      premiumActive: isPremiumActive(c.premiumUntil),
    }))
  },
})

export const setPremium = mutation({
  args: {
    token: v.string(),
    clientId: v.id("clients"),
    action: v.union(v.literal("add"), v.literal("lifetime"), v.literal("revoke")),
    days: v.optional(v.number()),
  },
  handler: async (ctx, a) => {
    await requireAdmin(ctx, a.token)
    const c = await ctx.db.get(a.clientId)
    if (!c) throw new Error("not found")
    let premiumUntil = c.premiumUntil
    if (a.action === "revoke") premiumUntil = 0
    else if (a.action === "lifetime") premiumUntil = -1
    else premiumUntil = extendPremium(c.premiumUntil, Math.max(1, a.days ?? 30))
    await ctx.db.patch(a.clientId, { premiumUntil })
  },
})

export const setBanned = mutation({
  args: { token: v.string(), clientId: v.id("clients"), banned: v.boolean() },
  handler: async (ctx, a) => {
    await requireAdmin(ctx, a.token)
    await ctx.db.patch(a.clientId, { banned: a.banned })
  },
})

export const deleteClient = mutation({
  args: { token: v.string(), clientId: v.id("clients") },
  handler: async (ctx, a) => {
    await requireAdmin(ctx, a.token)
    await ctx.db.delete(a.clientId)
  },
})

export const listPayments = query({
  args: { token: v.string() },
  handler: async (ctx, { token }) => {
    await requireAdmin(ctx, token)
    return await ctx.db.query("payments").order("desc").take(300)
  },
})

export const resolvePayment = mutation({
  args: { token: v.string(), paymentId: v.id("payments"), approve: v.boolean() },
  handler: async (ctx, a) => {
    await requireAdmin(ctx, a.token)
    if (a.approve) await markPaid(ctx, a.paymentId, "manual")
    else await ctx.db.patch(a.paymentId, { status: "rejected" })
  },
})

// ---------- settings ----------

export const getSettings = query({
  args: { token: v.string() },
  handler: async (ctx, { token }) => {
    await requireAdmin(ctx, token)
    const all = await loadSettings(ctx)
    const out: Record<string, string> = {}
    for (const key of Object.keys(DEFAULTS)) out[key] = all[key] ?? ""
    return { values: out, botConnected: !!all.botToken }
  },
})

export const saveSettings = mutation({
  args: { token: v.string(), values: v.record(v.string(), v.string()) },
  handler: async (ctx, { token, values }) => {
    await requireAdmin(ctx, token)
    if ("plans" in values && parsePlans(values.plans).length === 0) {
      throw new Error("plans: invalid JSON")
    }
    for (const [key, value] of Object.entries(values)) {
      if (!(key in DEFAULTS)) continue
      const row = await ctx.db
        .query("settings")
        .withIndex("by_key", (q) => q.eq("key", key))
        .unique()
      if (row) await ctx.db.patch(row._id, { value })
      else await ctx.db.insert("settings", { key, value })
    }
  },
})

// ---------- bot connection (Stars) ----------

export const storeBot = internalMutation({
  args: { botToken: v.string() },
  handler: async (ctx, { botToken }): Promise<string> => {
    const put = async (key: string, value: string) => {
      const row = await ctx.db
        .query("settings")
        .withIndex("by_key", (q) => q.eq("key", key))
        .unique()
      if (row) await ctx.db.patch(row._id, { value })
      else await ctx.db.insert("settings", { key, value })
    }
    const existing = (await loadSettings(ctx)).webhookSecret
    const secret = existing || randomHex(24)
    await put("botToken", botToken)
    await put("webhookSecret", secret)
    return secret
  },
})

// One button: validates the bot token, stores it and registers the webhook.
export const connectBot = action({
  args: { token: v.string(), botToken: v.string() },
  handler: async (ctx, a): Promise<{ username: string; webhook: string }> => {
    const ok = await ctx.runQuery(internal.admin.checkInternal, { token: a.token })
    if (!ok) throw new Error("unauthorized")
    const botToken = a.botToken.trim()
    const me = (await tgCall(botToken, "getMe", {})) as { username?: string }
    const secret = await ctx.runMutation(internal.admin.storeBot, { botToken })
    const site = process.env.CONVEX_SITE_URL
    if (!site) throw new Error("site url unavailable")
    const webhook = `${site}/telegram/webhook`
    await tgCall(botToken, "setWebhook", {
      url: webhook,
      secret_token: secret,
      allowed_updates: ["pre_checkout_query", "message"],
    })
    return { username: me.username ?? "", webhook }
  },
})
