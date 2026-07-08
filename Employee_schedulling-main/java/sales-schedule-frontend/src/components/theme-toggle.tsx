"use client";

import { useEffect, useState } from "react";

const KEY = "sales-schedule-theme";

export function ThemeToggle() {
  const [dark, setDark] = useState(false);

  useEffect(() => {
    setDark(document.documentElement.classList.contains("dark"));
  }, []);

  function toggle() {
    const next = !document.documentElement.classList.contains("dark");
    document.documentElement.classList.toggle("dark", next);
    localStorage.setItem(KEY, next ? "dark" : "light");
    setDark(next);
  }

  return (
    <button
      type="button"
      onClick={toggle}
      className="rounded-lg border border-slate-300/80 bg-[var(--card)] px-3 py-1.5 text-sm text-slate-700 shadow-sm transition hover:bg-white/60 dark:border-slate-600 dark:text-slate-200 dark:hover:bg-slate-700/60"
      aria-label="Toggle dark mode"
    >
      {dark ? "Light" : "Dark"}
    </button>
  );
}
