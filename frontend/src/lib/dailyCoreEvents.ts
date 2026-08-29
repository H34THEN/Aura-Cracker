/** Broadcast when Daily Core data should reload (e.g. after Oura ZIP ingest). */
export const DAILY_CORE_REFRESH_EVENT = "aura:daily-core-refresh";

export function notifyDailyCoreRefresh(): void {
  window.dispatchEvent(new CustomEvent(DAILY_CORE_REFRESH_EVENT));
}
