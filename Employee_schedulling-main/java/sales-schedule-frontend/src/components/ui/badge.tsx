type Props = { children: React.ReactNode; tone?: "neutral" | "ok" | "warn" | "bad" };

export function Badge({ children, tone = "neutral" }: Props) {
  const map = {
    neutral: "bg-slate-200 text-slate-800 dark:bg-slate-700 dark:text-slate-100",
    ok: "bg-emerald-200 text-emerald-900 dark:bg-emerald-900/50 dark:text-emerald-100",
    warn: "bg-amber-200 text-amber-900 dark:bg-amber-900/40 dark:text-amber-100",
    bad: "bg-rose-200 text-rose-900 dark:bg-rose-900/50 dark:text-rose-100",
  } as const;
  return (
    <span className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-medium ${map[tone]}`}>
      {children}
    </span>
  );
}
