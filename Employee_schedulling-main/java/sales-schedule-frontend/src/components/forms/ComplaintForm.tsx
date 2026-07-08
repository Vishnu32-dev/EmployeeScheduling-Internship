"use client";

import { useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { Button } from "@/components/ui/button";

export function ComplaintForm({ dealerId }: { dealerId: string }) {
  const supabase = createClient();
  const [description, setDescription] = useState("");
  const [msg, setMsg] = useState<string | null>(null);

  async function submit() {
    setMsg(null);
    const { error } = await supabase.from("complaints").insert({ dealer_id: dealerId, description });
    if (error) setMsg(error.message);
    else {
      setMsg("Complaint logged");
      setDescription("");
    }
  }

  return (
    <div className="space-y-2 rounded-xl border border-slate-200 bg-[var(--card)] p-4 dark:border-slate-700">
      <h3 className="font-semibold">Pre-usage complaint</h3>
      <textarea
        className="w-full rounded border border-slate-300 bg-white p-2 text-sm dark:border-slate-600 dark:bg-slate-900"
        rows={4}
        value={description}
        onChange={(e) => setDescription(e.target.value)}
      />
      <Button variant="primary" onClick={() => void submit()}>
        Submit
      </Button>
      {msg && <p className="text-sm">{msg}</p>}
    </div>
  );
}
