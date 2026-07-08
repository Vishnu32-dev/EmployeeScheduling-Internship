import type { SupabaseClient } from "@supabase/supabase-js";

function normalizeTime(raw: string | undefined | null): string {
  if (!raw) return "09:00:00";
  if (raw.includes("T")) {
    const t = raw.slice(11, 19);
    return t.length >= 8 ? t : `${t}:00`.slice(0, 8);
  }
  const m = raw.match(/^(\d{1,2}):(\d{2})(?::(\d{2}))?/);
  if (m) {
    const h = m[1].padStart(2, "0");
    const min = m[2].padStart(2, "0");
    const s = (m[3] ?? "00").padStart(2, "0");
    return `${h}:${min}:${s}`;
  }
  return raw.slice(0, 8);
}

type DealerVisitSol = {
  visitDate?: string | null;
  startTime?: string | null;
  durationMin?: number;
  dealer?: { dealerId?: string };
  assignedAsm?: { asmId?: string };
};

type ChActSol = {
  activityDate?: string | null;
  activityType?: string;
  weekNumber?: number;
  clusterHead?: { chId?: string };
};

type ZdActSol = {
  activityDate?: string | null;
  activityType?: string;
  weekNumber?: number;
  zonalDistributor?: { zdId?: string };
};

type RsmActSol = {
  activityDate?: string | null;
  activityType?: string;
  weekNumber?: number;
  rsm?: { rsmId?: string };
};

type SalesSolution = {
  dealerVisits?: DealerVisitSol[];
  chActivities?: ChActSol[];
  zdActivities?: ZdActSol[];
  rsmActivities?: RsmActSol[];
};

export async function persistSolutionToSupabase(
  supabase: SupabaseClient,
  runId: string,
  solution: SalesSolution,
) {
  const dvs = (solution.dealerVisits ?? [])
    .filter((v) => v.visitDate && v.startTime && v.dealer?.dealerId && v.assignedAsm?.asmId)
    .map((v) => ({
      run_id: runId,
      dealer_id: v.dealer!.dealerId!,
      asm_id: v.assignedAsm!.asmId!,
      visit_date: v.visitDate!,
      start_time: normalizeTime(v.startTime as string),
      duration_min: v.durationMin ?? 90,
    }));

  const chs = (solution.chActivities ?? [])
    .filter((a) => a.clusterHead?.chId && a.activityType)
    .map((a) => ({
      run_id: runId,
      ch_id: a.clusterHead!.chId!,
      activity_type: String(a.activityType),
      activity_date: a.activityDate ?? null,
      week_number: a.weekNumber ?? 0,
    }));

  const zds = (solution.zdActivities ?? [])
    .filter((a) => a.zonalDistributor?.zdId && a.activityType)
    .map((a) => ({
      run_id: runId,
      zd_id: a.zonalDistributor!.zdId!,
      activity_type: String(a.activityType),
      activity_date: a.activityDate ?? null,
      week_number: a.weekNumber ?? 0,
    }));

  const rsms = (solution.rsmActivities ?? [])
    .filter((a) => a.rsm?.rsmId && a.activityType)
    .map((a) => ({
      run_id: runId,
      rsm_id: a.rsm!.rsmId!,
      activity_type: String(a.activityType),
      activity_date: a.activityDate ?? null,
      week_number: a.weekNumber ?? 0,
    }));

  if (dvs.length) {
    const { error } = await supabase.from("dealer_visits").insert(dvs);
    if (error) throw error;
  }
  if (chs.length) {
    const { error } = await supabase.from("ch_activities").insert(chs);
    if (error) throw error;
  }
  if (zds.length) {
    const { error } = await supabase.from("zd_activities").insert(zds);
    if (error) throw error;
  }
  if (rsms.length) {
    const { error } = await supabase.from("rsm_activities").insert(rsms);
    if (error) throw error;
  }
}

export function parseScoreParts(score: string): { hard: string | null; soft: string | null } {
  if (!score || score === "N/A") return { hard: null, soft: null };
  const m = score.match(/^(-?\d+)hard\/(.*)soft$/i);
  if (m) return { hard: m[1], soft: m[2] };
  return { hard: null, soft: score };
}
