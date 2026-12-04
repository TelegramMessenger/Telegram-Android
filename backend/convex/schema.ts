import { defineSchema, defineTable } from "convex/server"
import { v } from "convex/values"
import { authTables } from "@convex-dev/auth/server"

export default defineSchema({
  ...authTables,

  // Users of the DeGram client app. Only account metadata, never message content.
  clients: defineTable({
    tgUserId: v.number(),
    username: v.optional(v.string()),
    firstName: v.optional(v.string()),
    appVersion: v.optional(v.string()),
    device: v.optional(v.string()),
    accountIds: v.array(v.number()),
    accountCount: v.number(),
    firstSeen: v.number(), // ms
    lastSeen: v.number(), // ms
    premiumUntil: v.number(), // 0 = none, -1 = lifetime, otherwise unix seconds
    banned: v.boolean(),
    note: v.optional(v.string()),
  })
    .index("by_tg", ["tgUserId"])
    .index("by_lastSeen", ["lastSeen"]),

  payments: defineTable({
    tgUserId: v.number(),
    method: v.union(v.literal("stars"), v.literal("gram")),
    plan: v.string(),
    amount: v.number(), // stars, or TON for method "gram"
    status: v.union(
      v.literal("pending"),
      v.literal("paid"),
      v.literal("rejected"),
      v.literal("expired"),
    ),
    code: v.string(),
    txRef: v.optional(v.string()),
    createdAt: v.number(),
    paidAt: v.optional(v.number()),
  })
    .index("by_code", ["code"])
    .index("by_tg", ["tgUserId"])
    .index("by_status", ["status"]),

  settings: defineTable({
    key: v.string(),
    value: v.string(),
  }).index("by_key", ["key"]),

  // Single row: admin password hash + brute-force lockout.
  admin: defineTable({
    salt: v.string(),
    passwordHash: v.string(),
    failCount: v.number(),
    lockUntil: v.number(),
  }),

  sessions: defineTable({
    tokenHash: v.string(),
    expires: v.number(),
  }).index("by_hash", ["tokenHash"]),
})
