import type { ButtonHTMLAttributes } from "react";

type Props = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary" | "ghost" | "danger";
};

export function Button({ variant = "primary", className = "", type = "button", ...rest }: Props) {
  const base =
    "inline-flex items-center justify-center rounded-lg px-4 py-2 text-sm font-medium transition disabled:opacity-50";
  const styles =
    variant === "primary"
      ? "bg-[var(--dusty)] text-white hover:opacity-90"
      : variant === "secondary"
        ? "border border-slate-300 bg-[var(--card)] text-slate-800 hover:bg-white/70 dark:border-slate-600 dark:text-slate-100 dark:hover:bg-slate-700/60"
        : variant === "danger"
          ? "bg-rose-600 text-white hover:bg-rose-700"
          : "text-slate-700 hover:bg-black/5 dark:text-slate-200 dark:hover:bg-white/10";
  return <button type={type} className={`${base} ${styles} ${className}`} {...rest} />;
}
