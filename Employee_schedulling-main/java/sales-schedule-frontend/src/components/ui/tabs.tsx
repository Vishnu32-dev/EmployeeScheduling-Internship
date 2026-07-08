"use client";

import { createContext, useContext, useMemo, useState } from "react";

type Ctx = { value: string; setValue: (v: string) => void };

const TabsCtx = createContext<Ctx | null>(null);

export function Tabs({
  defaultValue,
  children,
}: {
  defaultValue: string;
  children: React.ReactNode;
}) {
  const [value, setValue] = useState(defaultValue);
  const memo = useMemo(() => ({ value, setValue }), [value]);
  return <TabsCtx.Provider value={memo}>{children}</TabsCtx.Provider>;
}

export function TabList({ children, className = "" }: { children: React.ReactNode; className?: string }) {
  return (
    <div className={`flex flex-wrap gap-2 border-b border-slate-200 pb-2 dark:border-slate-700 ${className}`}>
      {children}
    </div>
  );
}

export function TabTrigger({ value, children }: { value: string; children: React.ReactNode }) {
  const ctx = useContext(TabsCtx);
  if (!ctx) throw new Error("TabTrigger outside Tabs");
  const active = ctx.value === value;
  return (
    <button
      type="button"
      onClick={() => ctx.setValue(value)}
      className={`rounded-md px-3 py-1.5 text-sm ${
        active
          ? "bg-[var(--sage)] text-white"
          : "text-slate-600 hover:bg-black/5 dark:text-slate-300 dark:hover:bg-white/10"
      }`}
    >
      {children}
    </button>
  );
}

export function TabPanel({ value, children }: { value: string; children: React.ReactNode }) {
  const ctx = useContext(TabsCtx);
  if (!ctx) throw new Error("TabPanel outside Tabs");
  if (ctx.value !== value) return null;
  return <div className="pt-4">{children}</div>;
}
