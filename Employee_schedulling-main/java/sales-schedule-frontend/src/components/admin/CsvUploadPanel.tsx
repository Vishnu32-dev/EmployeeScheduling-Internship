"use client";

import { useCallback, useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { parseSemicolonCsvSkip3 } from "@/lib/csv-parser";
import { Badge } from "@/components/ui/badge";

type RowKind = "dealer" | "asm" | "rsm" | "ch" | "zd";
type Status = "idle" | "pending" | "ok" | "error";

function parseYes(v: string) {
  return v.trim().toLowerCase() === "yes" || v.trim().toLowerCase() === "true";
}

function parseIntSafe(v: string) {
  const n = parseInt(v.replace(/,/g, "").trim(), 10);
  return Number.isFinite(n) ? n : 0;
}

function parseMoney(v: string) {
  const cleaned = v.replace(/[₹,\s]/g, "").trim();
  if (!cleaned) return 0;
  const n = Number(cleaned);
  return Number.isFinite(n) ? Math.trunc(n) : 0;
}

function mapDealer(cols: string[]) {
  return {
    dealer_id: cols[0] ?? "",
    store_name: cols[1] ?? "",
    city: cols[3] ?? "",
    lat: Number(cols[6] ?? 0) || 0,
    lon: Number(cols[7] ?? 0) || 0,
    asm_id: cols[8] ?? "",
    rsm_id: cols[9] ?? "",
    ch_id: cols[10] ?? "",
    zone: cols[11] ?? "",
    brand: cols[12] ?? "",
    tier: cols[13] ?? "",
    weekly_off: cols[14] ?? "",
    visit_duration_min: parseIntSafe(cols[15] ?? "0") || 90,
    visits_planned_monthly: parseIntSafe(cols[16] ?? "0") || 4,
    monthly_target_inr: parseMoney(cols[19] ?? "0"),
    has_draft_order: parseYes(cols[25] ?? ""),
    has_mop_violation: parseYes(cols[30] ?? ""),
  };
}

function mapAsm(cols: string[]) {
  if (cols.length >= 15) {
    return {
      asm_id: cols[0] ?? "",
      name: cols[1] ?? "",
      rsm_id: cols[2] ?? "",
      ch_id: cols[3] ?? "",
      zone: cols[4] ?? "",
      city: cols[6] ?? "",
      weekly_off: cols[11] ?? "",
      travel_limit_km: parseIntSafe(cols[12] ?? "0") || 60,
      home_lat: 0,
      home_lon: 0,
    };
  }
  return {
    asm_id: cols[0] ?? "",
    name: cols[1] ?? "",
    rsm_id: "",
    ch_id: "",
    zone: cols[2] ?? "",
    city: cols[4] ?? "",
    weekly_off: cols[9] ?? "",
    travel_limit_km: parseIntSafe(cols[10] ?? "0") || 60,
    home_lat: 0,
    home_lon: 0,
  };
}

function mapRsm(cols: string[]) {
  return {
    rsm_id: cols[0] ?? "",
    name: cols[1] ?? "",
    region: cols[2] ?? "",
    zone: cols[3] ?? "",
    ch_id: cols[4] ?? "",
    mobile: cols[5] ?? "",
    email: cols[6] ?? "",
    beat_visit_days_planned: parseIntSafe(cols[8] ?? "0") || 8,
    zd_review_days: parseIntSafe(cols[10] ?? "0") || 4,
    troubleshoot_days: parseIntSafe(cols[11] ?? "0") || 4,
    dealer_minimeet_days: parseIntSafe(cols[12] ?? "0") || 8,
    network_planning_day: !(cols[13] ?? "").trim() || parseYes(cols[13] ?? ""),
    market_dev_btl_day: !(cols[14] ?? "").trim() || parseYes(cols[14] ?? ""),
  };
}

function mapCh(cols: string[]) {
  return {
    ch_id: cols[0] ?? "",
    name: cols[1] ?? "",
    zone: cols[2] ?? "",
    mobile: cols[3] ?? "",
    email: cols[4] ?? "",
    beat_days_planned: parseIntSafe(cols[6] ?? "0") || 8,
    zd_review_days: parseIntSafe(cols[8] ?? "0") || 4,
    network_planning_day: !(cols[9] ?? "").trim() || parseYes(cols[9] ?? ""),
    btl_planning_day: !(cols[11] ?? "").trim() || parseYes(cols[11] ?? ""),
  };
}

function mapZd(cols: string[]) {
  return {
    zd_id: cols[0] ?? "",
    name: cols[1] ?? "",
    brand: cols[2] ?? "",
    zone: cols[3] ?? "",
    ch_id: cols[4] ?? "",
    lat: Number(cols[6] ?? 0) || 0,
    lon: Number(cols[7] ?? 0) || 0,
    dealer_visits_planned: parseIntSafe(cols[13] ?? "0") || 2,
  };
}

const CONFIG: {
  kind: RowKind;
  label: string;
  table: string;
  map: (cols: string[]) => Record<string, unknown>;
}[] = [
  { kind: "dealer", label: "Dealer Master", table: "dealers", map: mapDealer },
  { kind: "asm", label: "ASM", table: "asms", map: mapAsm },
  { kind: "rsm", label: "RSM", table: "rsms", map: mapRsm },
  { kind: "ch", label: "Cluster Head", table: "cluster_heads", map: mapCh },
  { kind: "zd", label: "ZD Master", table: "zonal_distributors", map: mapZd },
];

export function CsvUploadPanel() {
  const supabase = createClient();
  const [status, setStatus] = useState<Record<RowKind, { state: Status; msg?: string }>>({
    dealer: { state: "idle" },
    asm: { state: "idle" },
    rsm: { state: "idle" },
    ch: { state: "idle" },
    zd: { state: "idle" },
  });

  const onFile = useCallback(
    async (kind: RowKind, table: string, map: (cols: string[]) => Record<string, unknown>, file?: File) => {
      if (!file) return;
      setStatus((s) => ({ ...s, [kind]: { state: "pending" } }));
      try {
        const text = await file.text();
        const rows = parseSemicolonCsvSkip3(text).filter((r) => r.some((c) => c.length > 0));
        const payload = rows
          .map(map)
          .filter((r) => {
            const v = Object.values(r)[0];
            return typeof v === "string" && v.trim().length > 0;
          });
        const { error } = await supabase.from(table).upsert(payload, { onConflict: getPk(table) });
        if (error) throw error;
        setStatus((s) => ({ ...s, [kind]: { state: "ok", msg: `${payload.length} rows` } }));
      } catch (e: unknown) {
        const msg = e instanceof Error ? e.message : "Upload failed";
        setStatus((s) => ({ ...s, [kind]: { state: "error", msg } }));
      }
    },
    [supabase],
  );

  return (
    <section className="space-y-3 rounded-xl border border-slate-200 bg-[var(--card)] p-4 dark:border-slate-700">
      <h2 className="text-lg font-semibold">CSV uploads</h2>
      <p className="text-sm text-slate-600 dark:text-slate-400">
        Semicolon-separated files; title, subtitle, and header rows are skipped automatically.
      </p>
      <div className="space-y-3">
        {CONFIG.map((c) => (
          <div
            key={c.kind}
            className="flex flex-col gap-2 rounded-lg border border-slate-200/80 p-3 sm:flex-row sm:items-center sm:justify-between dark:border-slate-700/80"
          >
            <div className="font-medium">{c.label}</div>
            <div className="flex flex-wrap items-center gap-2">
              <input
                type="file"
                accept=".csv,text/csv"
                className="text-sm"
                onChange={(e) => {
                  const f = e.target.files?.[0];
                  void onFile(c.kind, c.table, c.map, f);
                  e.target.value = "";
                }}
              />
              <StatusBadge s={status[c.kind]} />
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}

function getPk(table: string) {
  switch (table) {
    case "dealers":
      return "dealer_id";
    case "asms":
      return "asm_id";
    case "rsms":
      return "rsm_id";
    case "cluster_heads":
      return "ch_id";
    case "zonal_distributors":
      return "zd_id";
    default:
      return undefined;
  }
}

function StatusBadge({ s }: { s: { state: Status; msg?: string } }) {
  if (s.state === "idle") return <Badge tone="neutral">Pending</Badge>;
  if (s.state === "pending") return <Badge tone="warn">Uploading…</Badge>;
  if (s.state === "ok") return <Badge tone="ok">Uploaded{s.msg ? ` (${s.msg})` : ""}</Badge>;
  return <Badge tone="bad">Error{s.msg ? `: ${s.msg}` : ""}</Badge>;
}
