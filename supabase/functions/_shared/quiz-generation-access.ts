const planBlockReasons = new Set([
  "trial period expired", "free trial expired", "trial expired", "expired trial",
  "trial period has expired", "license expired", "subscription expired",
]);

export function isPlanBlock(reason: string | null) {
  return planBlockReasons.has(reason?.trim().toLowerCase().replace(/[_-]+/g, " ") ?? "");
}
