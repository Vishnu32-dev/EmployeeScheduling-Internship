"use client";

import { useEffect, useMemo, useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { Tabs, TabList, TabPanel, TabTrigger } from "@/components/ui/tabs";
import { ScheduleTable } from "@/components/schedule/ScheduleTable";

export function ScheduleViewer() {
  const supabase = createClient();
  const [runId, setRunId] = useState<string | null>(null);
  const [dv, setDv] = useState<Record<string, unknown>[]>([]);
  const [chRowsState, setChRowsState] = useState<Record<string, unknown>[]>([]);
  const [zdRowsState, setZdRowsState] = useState<Record<string, unknown>[]>([]);
  const [rsmRowsState, setRsmRowsState] = useState<Record<string, unknown>[]>([]);
  const [asmFilter, setAsmFilter] = useState("");
  const [dateFrom, setDateFrom] = useState("");
  const [dateTo, setDateTo] = useState("");
  const [chFilter, setChFilter] = useState("");
  const [weekCh, setWeekCh] = useState("");
  const [zdFilter, setZdFilter] = useState("");
  const [weekZd, setWeekZd] = useState("");
  const [rsmFilter, setRsmFilter] = useState("");
  const [rsmType, setRsmType] = useState("");

  const loadLatestRun = async () => {
    const { data } = await supabase
      .from("dealer_visits")
      .select("run_id")
      .order("created_at", { ascending: false })
      .limit(1)
      .maybeSingle();
    setRunId((data?.run_id as string) ?? null);
  };

  const loadAll = async (rid: string | null) => {
    if (!rid) {
      setDv([]);
      setChRowsState([]);
      setZdRowsState([]);
      setRsmRowsState([]);
      return;
    }
    const [{ data: d1 }, { data: d2 }, { data: d3 }, { data: d4 }] = await Promise.all([
      supabase.from("dealer_visits").select("*").eq("run_id", rid),
      supabase.from("ch_activities").select("*").eq("run_id", rid),
      supabase.from("zd_activities").select("*").eq("run_id", rid),
      supabase.from("rsm_activities").select("*").eq("run_id", rid),
    ]);
    setDv(d1 ?? []);
    setChRowsState(d2 ?? []);
    setZdRowsState(d3 ?? []);
    setRsmRowsState(d4 ?? []);
  };

  useEffect(() => {
    void loadLatestRun();
  }, []);

  useEffect(() => {
    void loadAll(runId);
  }, [runId]);

  useEffect(() => {
    const channel = supabase
      .channel("schedule-realtime")
      .on(
        "postgres_changes",
        { event: "INSERT", schema: "public", table: "dealer_visits" },
        () => void loadLatestRun(),
      )
      .on(
        "postgres_changes",
        { event: "INSERT", schema: "public", table: "ch_activities" },
        () => void loadAll(runId),
      )
      .on(
        "postgres_changes",
        { event: "INSERT", schema: "public", table: "zd_activities" },
        () => void loadAll(runId),
      )
      .on(
        "postgres_changes",
        { event: "INSERT", schema: "public", table: "rsm_activities" },
        () => void loadAll(runId),
      )
      .subscribe();
    return () => {
      void supabase.removeChannel(channel);
    };
  }, [supabase, runId]);

  const dvRows = useMemo(() => {
    return dv.filter((r) => {
      if (asmFilter && String(r.asm_id) !== asmFilter) return false;
      if (dateFrom && String(r.visit_date) < dateFrom) return false;
      if (dateTo && String(r.visit_date) > dateTo) return false;
      return true;
    });
  }, [dv, asmFilter, dateFrom, dateTo]);

  const chFiltered = useMemo(() => {
    return chRowsState.filter((r) => {
      if (chFilter && String(r.ch_id) !== chFilter) return false;
      if (weekCh && String(r.week_number) !== weekCh) return false;
      return true;
    });
  }, [chRowsState, chFilter, weekCh]);

  const zdFiltered = useMemo(() => {
    return zdRowsState.filter((r) => {
      if (zdFilter && String(r.zd_id) !== zdFilter) return false;
      if (weekZd && String(r.week_number) !== weekZd) return false;
      return true;
    });
  }, [zdRowsState, zdFilter, weekZd]);

  const rsmFiltered = useMemo(() => {
    return rsmRowsState.filter((r) => {
      if (rsmFilter && String(r.rsm_id) !== rsmFilter) return false;
      if (rsmType && String(r.activity_type) !== rsmType) return false;
      return true;
    });
  }, [rsmRowsState, rsmFilter, rsmType]);

  return (
    <section className="space-y-3 rounded-xl border border-slate-200 bg-[var(--card)] p-4 dark:border-slate-700">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-semibold">Schedule viewer</h2>
        <div className="text-xs text-slate-500">Latest run: {runId ?? "—"}</div>
      </div>
      <Tabs defaultValue="dv">
        <TabList>
          <TabTrigger value="dv">Dealer visits</TabTrigger>
          <TabTrigger value="ch">CH schedule</TabTrigger>
          <TabTrigger value="zd">ZD schedule</TabTrigger>
          <TabTrigger value="rsm">RSM schedule</TabTrigger>
        </TabList>
        <TabPanel value="dv">
          <div className="mb-3 flex flex-wrap gap-2">
            <input
              className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
              placeholder="ASM id"
              value={asmFilter}
              onChange={(e) => setAsmFilter(e.target.value)}
            />
            <input
              type="date"
              className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
              value={dateFrom}
              onChange={(e) => setDateFrom(e.target.value)}
            />
            <input
              type="date"
              className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
              value={dateTo}
              onChange={(e) => setDateTo(e.target.value)}
            />
          </div>
          <ScheduleTable
            columns={[
              { key: "dealer_id", label: "Dealer" },
              { key: "asm_id", label: "ASM" },
              { key: "visit_date", label: "Date" },
              { key: "start_time", label: "Start" },
              { key: "duration_min", label: "Min" },
            ]}
            rows={dvRows as never}
          />
        </TabPanel>
        <TabPanel value="ch">
          <div className="mb-3 flex flex-wrap gap-2">
            <input
              className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
              placeholder="CH id"
              value={chFilter}
              onChange={(e) => setChFilter(e.target.value)}
            />
            <input
              className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
              placeholder="Week #"
              value={weekCh}
              onChange={(e) => setWeekCh(e.target.value)}
            />
          </div>
          <ScheduleTable
            columns={[
              { key: "ch_id", label: "CH" },
              { key: "activity_type", label: "Type" },
              { key: "activity_date", label: "Date" },
              { key: "week_number", label: "Week" },
            ]}
            rows={chFiltered as never}
          />
        </TabPanel>
        <TabPanel value="zd">
          <div className="mb-3 flex flex-wrap gap-2">
            <input
              className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
              placeholder="ZD id"
              value={zdFilter}
              onChange={(e) => setZdFilter(e.target.value)}
            />
            <input
              className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
              placeholder="Week #"
              value={weekZd}
              onChange={(e) => setWeekZd(e.target.value)}
            />
          </div>
          <ScheduleTable
            columns={[
              { key: "zd_id", label: "ZD" },
              { key: "activity_type", label: "Type" },
              { key: "activity_date", label: "Date" },
              { key: "week_number", label: "Week" },
            ]}
            rows={zdFiltered as never}
          />
        </TabPanel>
        <TabPanel value="rsm">
          <div className="mb-3 flex flex-wrap gap-2">
            <input
              className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
              placeholder="RSM id"
              value={rsmFilter}
              onChange={(e) => setRsmFilter(e.target.value)}
            />
            <input
              className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
              placeholder="Activity type"
              value={rsmType}
              onChange={(e) => setRsmType(e.target.value)}
            />
          </div>
          <ScheduleTable
            columns={[
              { key: "rsm_id", label: "RSM" },
              { key: "activity_type", label: "Type" },
              { key: "activity_date", label: "Date" },
              { key: "week_number", label: "Week" },
            ]}
            rows={rsmFiltered as never}
          />
        </TabPanel>
      </Tabs>
    </section>
  );
}
