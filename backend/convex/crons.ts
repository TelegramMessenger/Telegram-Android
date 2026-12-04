import { cronJobs } from "convex/server"
import { internal } from "./_generated/api"

const crons = cronJobs()

crons.interval("check ton payments", { minutes: 2 }, internal.payments.checkTon, {})
crons.interval("expire old payments", { hours: 6 }, internal.clientApi.expireOld, {})

export default crons
