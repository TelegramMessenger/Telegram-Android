import { httpRouter } from "convex/server"
import { httpAction } from "./_generated/server"
import { internal } from "./_generated/api"
import { auth } from "./auth"
import { tgCall } from "./lib"

const http = httpRouter()

auth.addHttpRoutes(http)

type Body = Record<string, unknown>

function json(data: unknown, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json" },
  })
}

async function readBody(req: Request): Promise<Body | null> {
  try {
    const b = await req.json()
    return b && typeof b === "object" ? (b as Body) : null
  } catch {
    return null
  }
}

const str = (x: unknown) => (typeof x === "string" ? x.slice(0, 200) : undefined)

// App -> backend: register the install, get premium status, limits and settings.
http.route({
  path: "/api/register",
  method: "POST",
  handler: httpAction(async (ctx, req) => {
    const b = await readBody(req)
    if (!b || typeof b.tgUserId !== "number") return json({ error: "bad_request" }, 400)
    const ids = Array.isArray(b.accountIds)
      ? b.accountIds.filter((x): x is number => typeof x === "number")
      : []
    const res = await ctx.runMutation(internal.clientApi.register, {
      tgUserId: b.tgUserId,
      username: str(b.username),
      firstName: str(b.firstName),
      appVersion: str(b.appVersion),
      device: str(b.device),
      accountIds: ids,
    })
    return json(res)
  }),
})

// App -> backend: start a premium purchase (stars or gram/TON).
http.route({
  path: "/api/pay/create",
  method: "POST",
  handler: httpAction(async (ctx, req) => {
    const b = await readBody(req)
    if (
      !b ||
      typeof b.tgUserId !== "number" ||
      typeof b.planId !== "string" ||
      (b.method !== "stars" && b.method !== "gram")
    ) {
      return json({ error: "bad_request" }, 400)
    }
    const p = await ctx.runMutation(internal.clientApi.createPayment, {
      tgUserId: b.tgUserId,
      method: b.method,
      planId: b.planId,
    })
    if (p.error !== null) return json({ error: p.error }, 400)

    if (b.method === "stars") {
      try {
        const url = await ctx.runAction(internal.payments.invoiceLink, {
          code: p.code,
          title: p.title,
          amount: p.amount,
        })
        return json({ method: "stars", code: p.code, url })
      } catch {
        return json({ error: "invoice_failed" }, 502)
      }
    }
    const nano = Math.round(p.amount * 1e9)
    return json({
      method: "gram",
      code: p.code,
      wallet: p.wallet,
      amount: p.amount,
      comment: p.code,
      url: `ton://transfer/${p.wallet}?amount=${nano}&text=${p.code}`,
    })
  }),
})

http.route({
  path: "/api/pay/status",
  method: "POST",
  handler: httpAction(async (ctx, req) => {
    const b = await readBody(req)
    if (!b || typeof b.code !== "string") return json({ error: "bad_request" }, 400)
    const p = await ctx.runQuery(internal.clientApi.paymentByCode, { code: b.code })
    return json({ status: p ? p.status : "unknown" })
  }),
})

// Telegram bot webhook: confirms Stars payments.
http.route({
  path: "/telegram/webhook",
  method: "POST",
  handler: httpAction(async (ctx, req) => {
    const secrets = await ctx.runQuery(internal.clientApi.getSecrets, {})
    if (
      !secrets.webhookSecret ||
      req.headers.get("x-telegram-bot-api-secret-token") !== secrets.webhookSecret
    ) {
      return new Response("forbidden", { status: 403 })
    }
    const upd = (await readBody(req)) as {
      pre_checkout_query?: { id: string; invoice_payload: string }
      message?: {
        successful_payment?: {
          invoice_payload: string
          telegram_payment_charge_id: string
        }
      }
    } | null
    if (!upd) return json({ ok: true })

    const pre = upd.pre_checkout_query
    if (pre) {
      const p = await ctx.runQuery(internal.clientApi.paymentByCode, {
        code: pre.invoice_payload,
      })
      const ok = !!p && p.status === "pending"
      await tgCall(secrets.botToken, "answerPreCheckoutQuery", {
        pre_checkout_query_id: pre.id,
        ok,
        ...(ok ? {} : { error_message: "Платёж не найден или уже оплачен" }),
      })
    }

    const sp = upd.message?.successful_payment
    if (sp) {
      await ctx.runMutation(internal.clientApi.settleByCode, {
        code: sp.invoice_payload,
        txRef: sp.telegram_payment_charge_id,
      })
    }
    return json({ ok: true })
  }),
})

export default http
