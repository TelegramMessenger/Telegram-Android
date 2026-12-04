import { v } from "convex/values"
import { internalMutation, internalQuery } from "./_generated/server"
import {
  isPremiumActive,
  loadSettings,
  markPaid,
  parsePlans,
} from "./lib"

export const register = internalMutation({
  args: {
    tgUserId: v.number(),
    username: v.optional(v.string()),
    firstName: v.optional(v.string()),
    appVersion: v.optional(v.string()),
    device: v.optional(v.string()),
    accountIds: v.array(v.number()),
  },
  handler: async (ctx, a) => {
    const now = Date.now()
    const accountIds = a.accountIds.slice(0, 50)
    const fields = {
      username: a.username,
      firstName: a.firstName,
      appVersion: a.appVersion,
      device: a.device,
      accountIds,
      accountCount: accountIds.length,
      lastSeen: now,
    }
    const existing = await ctx.db
      .query("clients")
      .withIndex("by_tg", (q) => q.eq("tgUserId", a.tgUserId))
      .unique()
    let premiumUntil = 0
    let banned = false
    if (existing) {
      await ctx.db.patch(existing._id, fields)
      premiumUntil = existing.premiumUntil
      banned = existing.banned
    } else {
      await ctx.db.insert("clients", {
        tgUserId: a.tgUserId,
        ...fields,
        firstSeen: now,
        premiumUntil: 0,
        banned: false,
      })
    }
    const s = await loadSettings(ctx)
    return {
      premium: isPremiumActive(premiumUntil),
      premiumUntil,
      banned,
      freeLimit: Number(s.freeLimit) || 30,
      premiumLimit: Number(s.premiumLimit) || 50,
      paymentsEnabled: s.paymentsEnabled === "true",
      ownerUsername: s.ownerUsername,
      announcement: s.announcement,
      maintenance: s.maintenance,
      minVersion: s.minVersion,
      plans: parsePlans(s.plans),
    }
  },
})

export const createPayment = internalMutation({
  args: {
    tgUserId: v.number(),
    method: v.union(v.literal("stars"), v.literal("gram")),
    planId: v.string(),
  },
  handler: async (ctx, a) => {
    const s = await loadSettings(ctx)
    if (s.paymentsEnabled !== "true") return { error: "payments_disabled" }
    const client = await ctx.db
      .query("clients")
      .withIndex("by_tg", (q) => q.eq("tgUserId", a.tgUserId))
      .unique()
    if (client?.banned) return { error: "banned" }
    const plan = parsePlans(s.plans).find((p) => p.id === a.planId)
    if (!plan) return { error: "unknown_plan" }
    if (a.method === "gram" && !s.tonWallet) return { error: "wallet_not_set" }
    const code = crypto.randomUUID().replace(/-/g, "").slice(0, 10)
    const amount = a.method === "stars" ? plan.stars : plan.ton
    const id = await ctx.db.insert("payments", {
      tgUserId: a.tgUserId,
      method: a.method,
      plan: plan.id,
      amount,
      status: "pending",
      code,
      createdAt: Date.now(),
    })
    return {
      error: null,
      id,
      code,
      amount,
      title: plan.title,
      wallet: s.tonWallet,
    }
  },
})

export const getSecrets = internalQuery({
  args: {},
  handler: async (ctx) => {
    const s = await loadSettings(ctx)
    return {
      botToken: s.botToken ?? "",
      webhookSecret: s.webhookSecret ?? "",
    }
  },
})

export const paymentByCode = internalQuery({
  args: { code: v.string() },
  handler: async (ctx, { code }) => {
    return await ctx.db
      .query("payments")
      .withIndex("by_code", (q) => q.eq("code", code))
      .unique()
  },
})

export const settleByCode = internalMutation({
  args: { code: v.string(), txRef: v.optional(v.string()) },
  handler: async (ctx, { code, txRef }) => {
    const p = await ctx.db
      .query("payments")
      .withIndex("by_code", (q) => q.eq("code", code))
      .unique()
    if (!p || p.status === "paid") return false
    await markPaid(ctx, p._id, txRef)
    return true
  },
})

export const pendingTon = internalQuery({
  args: {},
  handler: async (ctx) => {
    const s = await loadSettings(ctx)
    const pending = await ctx.db
      .query("payments")
      .withIndex("by_status", (q) => q.eq("status", "pending"))
      .collect()
    return {
      wallet: s.tonWallet,
      items: pending
        .filter((p) => p.method === "gram")
        .map((p) => ({
          code: p.code,
          nano: String(Math.round(p.amount * 1e9)),
        })),
    }
  },
})

export const expireOld = internalMutation({
  args: {},
  handler: async (ctx) => {
    const limit = Date.now() - 48 * 3600 * 1000
    const pending = await ctx.db
      .query("payments")
      .withIndex("by_status", (q) => q.eq("status", "pending"))
      .collect()
    for (const p of pending) {
      if (p.createdAt < limit) await ctx.db.patch(p._id, { status: "expired" })
    }
  },
})
