"use client";

import { useEffect, useState, useMemo } from "react";
import { createClient } from "@/lib/supabase/client";
import { Tabs, TabList, TabPanel, TabTrigger } from "@/components/ui/tabs";
import { ScheduleTable } from "@/components/schedule/ScheduleTable";
import { CalendarView } from "@/components/schedule/CalendarView";
import { ActivityBadge } from "@/components/schedule/ActivityBadge";
import { EscalationForm } from "@/components/forms/EscalationForm";
import { CreditLimitForm } from "@/components/forms/CreditLimitForm";

export default function ZdDashboardPage() {
  const supabase = createClient();
  const [zdId, setZdId] = useState("");
  const [rows, setRows] = useState<Record<string, unknown>[]>([]);
  const [esc, setEsc] = useState<Record<string, unknown>[]>([]);
  const [selectedDate, setSelectedDate] = useState<string | undefined>();

  useEffect(() => {
    (async () => {
      const {
        data: { user },
      } = await supabase.auth.getUser();
      if (!user) return;
      const { data: profile } = await supabase.from("profiles").select("role_id").eq("id", user.id).single();
      setZdId(profile?.role_id ?? "");
    })();
  }, [supabase]);

  const loadActs = async () => {
    if (!zdId) return;
    const { data } = await supabase
      .from("zd_activities")
      .select("*")
      .eq("zd_id", zdId)
      .order("activity_date", { ascending: true });
    setRows(data ?? []);
  };

  const loadEsc = async () => {
    if (!zdId) return;
    const { data } = await supabase
      .from("escalations")
      .select("*")
      .eq("raised_by_role", "zd")
      .eq("raised_by_id", zdId)
      .order("created_at", { ascending: false });
    setEsc(data ?? []);
  };

  useEffect(() => {
    void loadActs();
    void loadEsc();
  }, [zdId]);

  useEffect(() => {
    if (!zdId) return;
    const ch = supabase
      .channel(`zd-${zdId}`)
      .on(
        "postgres_changes",
        { event: "*", schema: "public", table: "zd_activities", filter: `zd_id=eq.${zdId}` },
        () => void loadActs(),
      )
      .subscribe();
    return () => void supabase.removeChannel(ch);
  }, [supabase, zdId]);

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

  return (
    <Tabs defaultValue="sched">
      <TabList>
        <TabTrigger value="sched">My schedule</TabTrigger>
        <TabTrigger value="esc">Escalations</TabTrigger>
        <TabTrigger value="credit">Credit limit</TabTrigger>
      </TabList>
      <TabPanel value="sched">
        <div className="space-y-6">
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
      </TabPanel>
      <TabPanel value="esc">
        {zdId && <EscalationForm raisedByRole="zd" raisedById={zdId} />}
        <h3 className="mt-6 font-semibold">Your escalations</h3>
        <ScheduleTable
          columns={[
            { key: "description", label: "Description" },
            { key: "status", label: "Status" },
            { key: "created_at", label: "When" },
          ]}
          rows={esc as never}
        />
      </TabPanel>
      <TabPanel value="credit">{zdId && <CreditLimitForm zdId={zdId} />}</TabPanel>
    </Tabs>
  );
}
