"use client";

import { useEffect, useMemo, useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { CalendarView } from "@/components/schedule/CalendarView";
import { ScheduleTable } from "@/components/schedule/ScheduleTable";
import { Button } from "@/components/ui/button";

export default function AsmDashboardPage() {
  const supabase = createClient();
  const [asmId, setAsmId] = useState("");
  const [asmCity, setAsmCity] = useState("");
  const [rows, setRows] = useState<any[]>([]);
  const [dealersMap, setDealersMap] = useState<Record<string, any>>({});
  const [selectedDate, setSelectedDate] = useState<string | undefined>();

  useEffect(() => {
    let cancelled = false;
    (async () => {
      const {
        data: { user },
      } = await supabase.auth.getUser();
      if (!user || cancelled) return;
      const { data: profile } = await supabase.from("profiles").select("role_id").eq("id", user.id).single();
      if (!cancelled) setAsmId(profile?.role_id ?? "");
    })();
    return () => {
      cancelled = true;
    };
  }, [supabase]);

  useEffect(() => {
    if (!asmId) return;
    let cancelled = false;
    (async () => {
      // Fetch visits, dealers for this ASM, and ASM's home city
      const [visitsRes, dealersRes, asmRes] = await Promise.all([
        supabase.from("dealer_visits").select("*").eq("asm_id", asmId).order("visit_date", { ascending: true }),
        supabase.from("dealers").select("dealer_id, store_name, city, lat, lon").eq("asm_id", asmId),
        supabase.from("asms").select("city").eq("asm_id", asmId).maybeSingle(),
      ]);

      if (!cancelled) {
        setRows(visitsRes.data ?? []);
        setAsmCity(asmRes.data?.city ?? "India"); // Fallback

        const dMap: Record<string, any> = {};
        for (const d of dealersRes.data ?? []) {
          dMap[d.dealer_id] = d;
        }
        setDealersMap(dMap);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [asmId, supabase]);

  useEffect(() => {
    if (!asmId) return;
    const channel = supabase
      .channel(`asm-${asmId}`)
      .on(
        "postgres_changes",
        { event: "*", schema: "public", table: "dealer_visits", filter: `asm_id=eq.${asmId}` },
        () => {
          void (async () => {
            const { data } = await supabase
              .from("dealer_visits")
              .select("*")
              .eq("asm_id", asmId)
              .order("visit_date", { ascending: true });
            setRows(data ?? []);
          })();
        },
      )
      .subscribe();
    return () => void supabase.removeChannel(channel);
  }, [supabase, asmId]);

  const days = useMemo(() => {
    const keys = new Set<string>();
    for (const r of rows) {
      if (r.visit_date) keys.add(String(r.visit_date));
    }
    const list = Array.from(keys)
      .sort()
      .map((k) => ({ key: k, label: k }));
    return list.length ? list : [{ key: "none", label: "No visits yet" }];
  }, [rows]);

  // Handle detailed view rendering
  const renderDetails = (dateKey: string) => {
    const visitsForDay = rows.filter((r) => String(r.visit_date) === dateKey);

    if (visitsForDay.length === 0) return <p className="text-sm text-slate-500">No visits scheduled.</p>;

    return (
      <div className="space-y-4">
        {visitsForDay.map((v) => {
          const dealer = dealersMap[v.dealer_id];
          const dealerName = dealer?.store_name || v.dealer_id;
          const dealerCity = dealer?.city || "Unknown";
          
          let mapsUrl = "";
          if (dealer && dealer.lat && dealer.lon) {
            // Google Maps Directions from ASM City to Dealer Lat/Lon
            mapsUrl = `https://www.google.com/maps/dir/?api=1&origin=${encodeURIComponent(
              asmCity
            )}&destination=${dealer.lat},${dealer.lon}&travelmode=driving`;
          }

          return (
            <div key={v.id} className="rounded-lg border border-slate-100 p-3 shadow-sm dark:border-slate-700/50 dark:bg-slate-800/50">
              <div className="flex justify-between items-start mb-2">
                <div>
                  <div className="font-medium text-slate-900 dark:text-slate-100">{dealerName}</div>
                  <div className="text-xs text-slate-500">{dealerCity}</div>
                </div>
                <div className="text-right">
                  <div className="text-sm font-semibold text-slate-700 dark:text-slate-200">
                    {String(v.start_time).substring(0, 5)}
                  </div>
                  <div className="text-xs text-slate-500">{v.duration_min} min</div>
                </div>
              </div>
              
              {mapsUrl ? (
                <div className="mt-3">
                  <a href={mapsUrl} target="_blank" rel="noreferrer">
                    <Button variant="secondary" className="w-full text-xs h-8">
                      Directions (Maps)
                    </Button>
                  </a>
                </div>
              ) : (
                <div className="mt-3 text-xs text-slate-400 italic">Location data missing</div>
              )}
            </div>
          );
        })}
      </div>
    );
  };

  return (
    <div className="space-y-6">
      <h1 className="text-xl font-semibold">ASM schedule</h1>
      
      <CalendarView
        days={days}
        selectedKey={selectedDate}
        onSelect={(key) => setSelectedDate(key === "none" ? undefined : key)}
        renderDetails={renderDetails}
        renderDay={(key) =>
          key === "none"
            ? null
            : rows
                .filter((r) => String(r.visit_date) === key)
                .map((r) => {
                  const dealerName = dealersMap[r.dealer_id]?.store_name || r.dealer_id;
                  return (
                    <div key={String(r.id)} className="rounded bg-white/80 px-1 py-0.5 text-[11px] truncate dark:bg-slate-900/80">
                      {String(r.start_time).substring(0, 5)} - {dealerName}
                    </div>
                  );
                })
        }
      />

      <div className="pt-6">
        <h2 className="mb-4 text-lg font-semibold">All Visits</h2>
        <ScheduleTable
          columns={[
            { key: "visit_date", label: "Date" },
            { key: "dealer_id", label: "Dealer ID" },
            { key: "start_time", label: "Start" },
            { key: "duration_min", label: "Min" },
          ]}
          rows={rows as never}
        />
      </div>
    </div>
  );
}
