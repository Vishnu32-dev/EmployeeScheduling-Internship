"use client";

const MAP: Record<string, string> = {
  WEEKLY_CLOSING: "bg-blue-200 text-blue-900 dark:bg-blue-900/50 dark:text-blue-100",
  DEALER_VISIT: "bg-emerald-200 text-emerald-900 dark:bg-emerald-900/50 dark:text-emerald-100",
  ZD_VISIT: "bg-amber-200 text-amber-900 dark:bg-amber-900/40 dark:text-amber-100",
  TROUBLESHOOTING: "bg-rose-200 text-rose-900 dark:bg-rose-900/50 dark:text-rose-100",
  NETWORK_PLANNING: "bg-violet-200 text-violet-900 dark:bg-violet-900/50 dark:text-violet-100",
  BTL_PLANNING: "bg-orange-200 text-orange-900 dark:bg-orange-900/40 dark:text-orange-100",
  COMPETITION_ANALYSIS: "bg-teal-200 text-teal-900 dark:bg-teal-900/50 dark:text-teal-100",
};

export function ActivityBadge({ type }: { type: string }) {
  const cls = MAP[type] ?? "bg-slate-200 text-slate-800 dark:bg-slate-700 dark:text-slate-100";
  return (
    <span className={`inline-flex rounded-md px-2 py-0.5 text-xs font-medium ${cls}`}>{type}</span>
  );
}
