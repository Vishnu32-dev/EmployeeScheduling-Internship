"use client";

import { useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { Button } from "@/components/ui/button";

export function CreditLimitForm({ zdId }: { zdId: string }) {
  const supabase = createClient();
  const [action, setAction] = useState("Increase");
  const [file, setFile] = useState<File | null>(null);
  const [msg, setMsg] = useState<string | null>(null);

  async function submit() {
    setMsg(null);
    let documentUrl: string | null = null;
    if (file) {
      const path = `${zdId}/${Date.now()}-${file.name}`;
      const { error: upErr } = await supabase.storage.from("credit-docs").upload(path, file, { upsert: true });
      if (upErr) {
        setMsg(upErr.message);
        return;
      }
      const { data } = supabase.storage.from("credit-docs").getPublicUrl(path);
      documentUrl = data.publicUrl;
    }
    const { error } = await supabase.from("credit_limit_requests").insert({
      zd_id: zdId,
      action,
      document_url: documentUrl,
    });
    if (error) setMsg(error.message);
    else {
      setMsg("Request submitted");
      setFile(null);
    }
  }

  return (
    <div className="space-y-2 rounded-xl border border-slate-200 bg-[var(--card)] p-4 dark:border-slate-700">
      <h3 className="font-semibold">Credit limit</h3>
      <select
        className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
        value={action}
        onChange={(e) => setAction(e.target.value)}
      >
        <option>Increase</option>
        <option>Decrease</option>
        <option>Review</option>
      </select>
      <input type="file" onChange={(e) => setFile(e.target.files?.[0] ?? null)} />
      <Button variant="primary" onClick={() => void submit()}>
        Submit
      </Button>
      {msg && <p className="text-sm">{msg}</p>}
    </div>
  );
}
