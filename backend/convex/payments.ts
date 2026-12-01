import { v } from "convex/values"
import { internal } from "./_generated/api"
import { internalAction } from "./_generated/server"
import { tgCall } from "./lib"

// Telegram Stars invoice. Stars go to the balance of the bot owner.
export const invoiceLink = internalAction({
  args: { code: v.string(), title: v.string(), amount: v.number() },
  handler: async (ctx, a): Promise<string> => {
    const { botToken } = await ctx.runQuery(internal.clientApi.getSecrets, {})
    const link = await tgCall(botToken, "createInvoiceLink", {
      title: `DeGram Premium: ${a.title}`,
      description: "Личный премиум DeGram: до 50 аккаунтов и все функции",
      payload: a.code,
      currency: "XTR",
      prices: [{ label: a.title, amount: Math.round(a.amount) }],
    })
    return String(link)
  },
})

type TonTx = {
  transaction_id?: { hash?: string }
  in_msg?: { value?: string; message?: string }
}

// Polls the TON wallet and settles pending "gram" payments by comment code.
export const checkTon = internalAction({
  args: {},
  handler: async (ctx) => {
    const { wallet, items } = await ctx.runQuery(
      internal.clientApi.pendingTon,
      {},
    )
    if (!wallet || items.length === 0) return
    const res = await fetch(
      `https://toncenter.com/api/v2/getTransactions?address=${encodeURIComponent(wallet)}&limit=50`,
    )
    if (!res.ok) return
    const data = (await res.json()) as { ok?: boolean; result?: TonTx[] }
    if (!data.ok || !data.result) return
    for (const tx of data.result) {
      const comment = tx.in_msg?.message?.trim()
      const value = tx.in_msg?.value
      if (!comment || !value) continue
      const item = items.find((i) => i.code === comment)
      if (!item) continue
      if (BigInt(value) >= BigInt(item.nano)) {
        await ctx.runMutation(internal.clientApi.settleByCode, {
          code: item.code,
          txRef: tx.transaction_id?.hash,
        })
      }
    }
  },
})
