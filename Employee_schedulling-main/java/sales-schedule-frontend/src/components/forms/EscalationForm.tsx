"use client";

import { useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { Button } from "@/components/ui/button";

export function EscalationForm({
  raisedByRole,
  raisedById,
}: {
  raisedByRole: "zd" | "dealer";
  raisedById: string;
}) {
  const supabase = createClient();
  const [description, setDescription] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [msg, setMsg] = useState<string | null>(null);

  async function submit() {
    setMsg(null);
    let attachmentUrl: string | null = null;
    if (file) {
      const path = `${raisedById}/${Date.now()}-${file.name}`;
      const { error: upErr } = await supabase.storage.from("escalations").upload(path, file, {
        upsert: true,
      });
      if (upErr) {
        setMsg(upErr.message);
        return;
      }
      const { data } = supabase.storage.from("escalations").getPublicUrl(path);
      attachmentUrl = data.publicUrl;
    }
    const { error } = await supabase.from("escalations").insert({
      raised_by_role: raisedByRole,
      raised_by_id: raisedById,
      description,
      attachment_url: attachmentUrl,
    });
    if (error) setMsg(error.message);
    else {
      setMsg("Submitted");
      setDescription("");
      setFile(null);
    }
  }

  return (
    <div className="space-y-2 rounded-xl border border-slate-200 bg-[var(--card)] p-4 dark:border-slate-700">
      <h3 className="font-semibold">New escalation</h3>
      <textarea
        className="w-full rounded border border-slate-300 bg-white p-2 text-sm dark:border-slate-600 dark:bg-slate-900"
        rows={4}
        value={description}
        onChange={(e) => setDescription(e.target.value)}
        placeholder="Describe the issue"
      />
      <input type="file" onChange={(e) => setFile(e.target.files?.[0] ?? null)} />
      <Button variant="primary" onClick={() => void submit()}>
        Submit
      </Button>
      {msg && <p className="text-sm text-slate-600 dark:text-slate-300">{msg}</p>}
    </div>
  );
}
