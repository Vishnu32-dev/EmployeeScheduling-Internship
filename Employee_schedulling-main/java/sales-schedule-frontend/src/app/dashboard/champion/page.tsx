"use client";

import { useEffect, useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { ChampionUploads } from "@/components/forms/ChampionUploads";

export default function ChampionDashboardPage() {
  const supabase = createClient();
  const [championId, setChampionId] = useState("");

  useEffect(() => {
    (async () => {
      const {
        data: { user },
      } = await supabase.auth.getUser();
      if (!user) return;
      const { data: profile } = await supabase.from("profiles").select("role_id").eq("id", user.id).single();
      setChampionId(profile?.role_id ?? "");
    })();
  }, [supabase]);

  return (
    <div className="space-y-4">
      <h1 className="text-xl font-semibold">Champion uploads</h1>
      {championId ? (
        <ChampionUploads championId={championId} />
      ) : (
        <p className="text-sm text-slate-600">Set profiles.role_id to your champion identifier.</p>
      )}
    </div>
  );
}
