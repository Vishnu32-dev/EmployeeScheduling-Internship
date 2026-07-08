"use client";

import { useEffect, useMemo, useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { ScheduleTable } from "@/components/schedule/ScheduleTable";
import { CalendarView } from "@/components/schedule/CalendarView";
import { ActivityBadge } from "@/components/schedule/ActivityBadge";

export default function ChDashboardPage() {
  const supabase = createClient();
  const [chId, setChId] = useState("");
  const [rows, setRows] = useState<Record<string, unknown>[]>([]);
  const [selectedDate, setSelectedDate] = useState<string | undefined>();

  useEffect(() => {
    (async () => {
      const {
        data: { user },
      } = await supabase.auth.getUser();
      if (!user) return;
      const { data: profile } = await supabase.from("profiles").select("role_id").eq("id", user.id).single();
      setChId(profile?.role_id ?? "");
    })();
  }, [supabase]);

  const load = async () => {
    if (!chId) return;
    const { data } = await supabase
      .from("ch_activities")
      .select("*")
      .eq("ch_id", chId)
      .order("week_number", { ascending: true });
    setRows(data ?? []);
  };

  useEffect(() => {
    void load();
  }, [chId]);

  useEffect(() => {
    if (!chId) return;
    const ch = supabase
      .channel(`ch-${chId}`)
      .on(
        "postgres_changes",
        { event: "*", schema: "public", table: "ch_activities", filter: `ch_id=eq.${chId}` },
        () => void load(),
      )
      .subscribe();
    return () => void supabase.removeChannel(ch);
  }, [supabase, chId]);

  const days = useMemo(() => {
    const keys = new Set<string>();
    for (const r of rows) {
      if (r.activity_date) keys.add(String(r.activity_date));
    }
    const list = Array.from(keys)
      .sort()
      .map((k) => ({ key: k, label: k }));
    return list.length ? list : [{ key: "none", label: "No activities yet" }];
  }, [rows]);

  const renderDetails = (dateKey: string) => {
    const acts = rows.filter((r) => String(r.activity_date) === dateKey);
    if (acts.length === 0) return <p className="text-sm text-slate-500">No activities scheduled.</p>;

    return (
      <div className="space-y-3">
        {acts.map((a: any) => (
          <div key={a.id} className="flex flex-col gap-1 rounded-lg border border-slate-100 p-3 shadow-sm dark:border-slate-700/50 dark:bg-slate-800/50">
            <div><ActivityBadge type={a.activity_type} /></div>
            <div className="mt-1 text-xs text-slate-500">Week {a.week_number}</div>
          </div>
        ))}
      </div>
    );
  };

  const grouped = useMemo(() => {
    const m = new Map<number, Record<string, unknown>[]>();
    for (const r of rows) {
      const w = Number(r.week_number ?? 0);
      m.set(w, [...(m.get(w) ?? []), r]);
    }
    return Array.from(m.entries()).sort((a, b) => a[0] - b[0]);
  }, [rows]);

  return (
    <div className="space-y-6">
      <h1 className="text-xl font-semibold">Cluster head schedule</h1>
      
      <CalendarView
        days={days}
        selectedKey={selectedDate}
        onSelect={(key) => setSelectedDate(key === "none" ? undefined : key)}
        renderDetails={renderDetails}
        renderDay={(key) =>
          key === "none"
            ? null
            : rows
                .filter((r) => String(r.activity_date) === key)
                .map((r: any) => (
                  <div key={r.id} className="mb-1 truncate w-full text-left">
                    <ActivityBadge type={r.activity_type} />
                  </div>
                ))
        }
      />

      <div className="pt-6">
        <h2 className="mb-4 text-lg font-semibold">All Activities (By Week)</h2>
        {grouped.map(([week, list]) => (
          <div key={week} className="mb-6">
            <h2 className="mb-2 text-sm font-semibold text-slate-600 dark:text-slate-300">Week {week}</h2>
            <ScheduleTable
              columns={[
                { key: "activity_date", label: "Date" },
                { key: "activity_type", label: "Type" },
              ]}
              rows={list as never}
            />
          </div>
        ))}
      </div>
    </div>
  );
}
