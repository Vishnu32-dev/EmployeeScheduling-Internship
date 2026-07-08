"use client";

import { ReactNode, useMemo } from "react";

export function CalendarView({
  days,
  renderDay,
  selectedKey,
  onSelect,
  renderDetails,
}: {
  days: { key: string; label: string }[];
  renderDay: (key: string) => ReactNode;
  selectedKey?: string;
  onSelect?: (key: string) => void;
  renderDetails?: (key: string) => ReactNode;
}) {
  const { year, month, daysInMonth, startOffset, monthName } = useMemo(() => {
    const firstDateStr = days.find((d) => d.key !== "none")?.key;
    const date = firstDateStr ? new Date(firstDateStr) : new Date();
    const y = date.getFullYear();
    const m = date.getMonth();
    return {
      year: y,
      month: m,
      daysInMonth: new Date(y, m + 1, 0).getDate(),
      startOffset: new Date(y, m, 1).getDay(),
      monthName: date.toLocaleString("default", { month: "long" }),
    };
  }, [days]);

  const weekDays = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];

  return (
    <div className="flex flex-col lg:flex-row gap-6 items-stretch">
      {/* Calendar Grid */}
      <div className="flex-1 rounded-xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-700 dark:bg-slate-800 flex flex-col">
        <div className="mb-4 text-lg font-semibold text-center text-slate-800 dark:text-slate-100">
          {monthName} {year}
        </div>
        <div className="grid grid-cols-7 gap-1 flex-1">
          {weekDays.map((wd) => (
            <div key={wd} className="text-center text-xs font-semibold text-slate-500 py-2">
              {wd}
            </div>
          ))}
          {Array.from({ length: startOffset }).map((_, i) => (
            <div key={`empty-${i}`} className="min-h-[100px] rounded-lg bg-slate-50 dark:bg-slate-800/30"></div>
          ))}
          {Array.from({ length: daysInMonth }).map((_, i) => {
            const d = i + 1;
            const dateKey = `${year}-${String(month + 1).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
            const isSelected = selectedKey === dateKey;
            const hasData = days.some((day) => day.key === dateKey);

            return (
              <div
                key={dateKey}
                onClick={() => onSelect?.(dateKey)}
                className={`min-h-[100px] flex flex-col cursor-pointer rounded-lg border p-1 sm:p-2 text-xs transition-colors overflow-hidden ${
                  isSelected
                    ? "border-blue-500 bg-blue-50 dark:border-blue-500 dark:bg-blue-900/30"
                    : hasData
                    ? "border-slate-200 bg-white hover:bg-slate-50 dark:border-slate-600 dark:bg-slate-700/60 dark:hover:bg-slate-700"
                    : "border-slate-100 bg-slate-50/50 hover:bg-slate-100 dark:border-slate-800 dark:bg-slate-800/30 dark:hover:bg-slate-800/60"
                }`}
              >
                <div className={`mb-1 font-semibold ${isSelected ? "text-blue-700 dark:text-blue-300" : "text-slate-600 dark:text-slate-400"}`}>
                  {d}
                </div>
                <div className="space-y-1 flex-1 overflow-y-auto hide-scrollbar">
                  {renderDay(dateKey)}
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Details View */}
      {selectedKey && renderDetails && (
        <div className="w-full lg:w-1/3 shrink-0 rounded-xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-700 dark:bg-slate-800 flex flex-col h-[calc(100vh-12rem)] min-h-[500px] lg:h-auto">
          <h3 className="mb-4 text-lg font-semibold border-b border-slate-100 dark:border-slate-700 pb-2 shrink-0">
            Details: {selectedKey}
          </h3>
          <div className="flex-1 overflow-y-auto pr-2 custom-scrollbar">
            {renderDetails(selectedKey)}
          </div>
        </div>
      )}
    </div>
  );
}
