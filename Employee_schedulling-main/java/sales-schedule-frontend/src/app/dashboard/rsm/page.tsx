"use client";

import { useEffect, useState, useMemo } from "react";
import { createClient } from "@/lib/supabase/client";
import { ActivityBadge } from "@/components/schedule/ActivityBadge";
import { ScheduleTable } from "@/components/schedule/ScheduleTable";
import { CalendarView } from "@/components/schedule/CalendarView";

export default function RsmDashboardPage() {
  const supabase = createClient();
  const [rsmId, setRsmId] = useState("");
  const [rows, setRows] = useState<Record<string, unknown>[]>([]);

  useEffect(() => {
    (async () => {
      const {
        data: { user },
      } = await supabase.auth.getUser();
      if (!user) return;
      const { data: profile } = await supabase.from("profiles").select("role_id").eq("id", user.id).single();
      setRsmId(profile?.role_id ?? "");
    })();
  }, [supabase]);

  const load = async () => {
    if (!rsmId) return;
    const { data } = await supabase
      .from("rsm_activities")
      .select("*")
      .eq("rsm_id", rsmId)
      .order("activity_date", { ascending: true });
    setRows(data ?? []);
  };

  useEffect(() => {
    void load();
  }, [rsmId]);

  useEffect(() => {
    if (!rsmId) return;
    const ch = supabase
      .channel(`rsm-${rsmId}`)
      .on(
        "postgres_changes",
        { event: "*", schema: "public", table: "rsm_activities", filter: `rsm_id=eq.${rsmId}` },
        () => void load(),
      )
      .subscribe();
    return () => void supabase.removeChannel(ch);
  }, [supabase, rsmId]);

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

  const [selectedDate, setSelectedDate] = useState<string | undefined>();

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

  return (
    <div className="space-y-6">
      <h1 className="text-xl font-semibold">RSM activities</h1>
      <div className="flex flex-wrap gap-2 text-xs">
        {["WEEKLY_CLOSING", "DEALER_VISIT", "ZD_VISIT", "TROUBLESHOOTING", "NETWORK_PLANNING", "BTL_PLANNING"].map(
          (t) => (
            <ActivityBadge key={t} type={t} />
          ),
        )}
      </div>
      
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
        <h2 className="mb-4 text-lg font-semibold">All Activities</h2>
        <ScheduleTable
          columns={[
            { key: "activity_date", label: "Date" },
            { key: "activity_type", label: "Type" },
            { key: "week_number", label: "Week" },
          ]}
          rows={rows as never}
        />
      </div>
    </div>
  );
}
