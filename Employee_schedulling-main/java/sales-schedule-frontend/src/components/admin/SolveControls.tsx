"use client";

import { useCallback, useEffect, useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { getSolution, getSolverStatus, postSolveFromDb, putStop, exportCsvUrl } from "@/lib/quarkus";
import { parseScoreParts, persistSolutionToSupabase } from "@/lib/solution-persist";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";

const ACTIVE = new Set(["SOLVING_ACTIVE", "SOLVING_SCHEDULED", "SOLVING_PAUSED"]);

export function SolveControls() {
  const supabase = createClient();
  const [solverStatus, setSolverStatus] = useState<string>("NOT_STARTED");
  const [score, setScore] = useState<string>("N/A");
  const [busy, setBusy] = useState(false);
  const [lastRun, setLastRun] = useState<string | null>(null);

  const refreshStatus = useCallback(async () => {
    try {
      const s = await getSolverStatus();
      setSolverStatus(s.solverStatus);
      setScore(s.score);
      return s;
    } catch {
      setSolverStatus("ERROR");
      return null;
    }
  }, []);

  useEffect(() => {
    void refreshStatus();
  }, [refreshStatus]);

  async function onSolve() {
    setBusy(true);
    try {
      const res = await postSolveFromDb();
      if (!res.ok) {
        const t = await res.text();
        throw new Error(t || `HTTP ${res.status}`);
      }
      let status = (await refreshStatus())?.solverStatus;
      for (let i = 0; i < 600 && status && ACTIVE.has(status); i++) {
        await new Promise((r) => setTimeout(r, 2000));
        status = (await refreshStatus())?.solverStatus;
      }
      const solution = await getSolution();
      const runId = String(Date.now());
      await persistSolutionToSupabase(supabase, runId, solution as never);
      setLastRun(runId);
    } catch (e) {
      console.error(e);
      alert(e instanceof Error ? e.message : "Solve failed");
    } finally {
      setBusy(false);
      await refreshStatus();
    }
  }

  async function onStop() {
    try {
      await putStop();
    } finally {
      await refreshStatus();
    }
  }

  const parts = parseScoreParts(score);
  const hardOk = parts.hard === "0";

  return (
    <section className="space-y-3 rounded-xl border border-slate-200 bg-[var(--card)] p-4 dark:border-slate-700">
      <h2 className="text-lg font-semibold">Solve</h2>
      <div className="flex flex-wrap items-center gap-2">
        <Button disabled={busy} variant="primary" onClick={() => void onSolve()}>
          Solve (from Supabase)
        </Button>
        <Button variant="secondary" onClick={() => void onStop()}>
          Stop
        </Button>
        <a className="text-sm font-medium text-[var(--dusty)] underline" href={exportCsvUrl()}>
          Export CSV
        </a>
        <Badge tone={ACTIVE.has(solverStatus) ? "warn" : "neutral"}>{solverStatus}</Badge>
        <Badge tone={hardOk ? "ok" : parts.hard ? "bad" : "neutral"}>Score: {score}</Badge>
        {lastRun && <span className="text-xs text-slate-500">Last run: {lastRun}</span>}
      </div>
      <p className="text-xs text-slate-500">
        Uses Quarkus{" "}
        <code className="rounded bg-black/5 px-1 dark:bg-white/10">POST /sales-schedule/solve-from-db</code> then
        writes the solution to Supabase with a new <code className="rounded bg-black/5 px-1 dark:bg-white/10">run_id</code>.
      </p>
    </section>
  );
}
