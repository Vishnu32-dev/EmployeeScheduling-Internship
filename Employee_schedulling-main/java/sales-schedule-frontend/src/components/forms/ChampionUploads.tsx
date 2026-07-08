"use client";

import { useEffect, useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { Button } from "@/components/ui/button";
import { ScheduleTable } from "@/components/schedule/ScheduleTable";

const SECTIONS: { type: string; label: string; multi: boolean }[] = [
  { type: "self_checkin_photo", label: "Self check-in photo", multi: true },
  { type: "showroom_photo", label: "Showroom photo", multi: true },
  { type: "focus_product_display", label: "Focus product display", multi: true },
  { type: "footfall_count", label: "Footfall count & failed conversion", multi: false },
  { type: "warranty_registration", label: "Warranty registration", multi: false },
  { type: "daily_feedback", label: "Daily morning & evening feedback", multi: false },
];

export function ChampionUploads({ championId }: { championId: string }) {
  const supabase = createClient();
  const [history, setHistory] = useState<Record<string, unknown>[]>([]);

  async function refresh() {
    const { data } = await supabase
      .from("champion_uploads")
      .select("*")
      .eq("champion_id", championId)
      .order("created_at", { ascending: false });
    setHistory(data ?? []);
  }

  useEffect(() => {
    void refresh();
  }, [championId]);

  async function uploadSection(
    uploadType: string,
    multi: boolean,
    files: FileList | null | undefined,
    textFeedback?: string,
  ) {
    const hasText = textFeedback && textFeedback.trim().length > 0;
    if (!files?.length && !hasText) return;
    const urls: string[] = [];
    if (files?.length) {
      const list = multi ? Array.from(files) : [files[0]];
      for (const file of list) {
        const path = `${championId}/${uploadType}/${Date.now()}-${file.name}`;
        const { error } = await supabase.storage.from("champion-uploads").upload(path, file, { upsert: true });
        if (error) {
          alert(error.message);
          return;
        }
        const { data } = supabase.storage.from("champion-uploads").getPublicUrl(path);
        urls.push(data.publicUrl);
      }
    }
    const { error } = await supabase.from("champion_uploads").insert({
      champion_id: championId,
      upload_type: uploadType,
      file_urls: urls,
      text_feedback: textFeedback ?? null,
    });
    if (error) alert(error.message);
    await refresh();
  }

  return (
    <div className="space-y-6">
      {SECTIONS.map((s) => (
        <div key={s.type} className="rounded-xl border border-slate-200 bg-[var(--card)] p-4 dark:border-slate-700">
          <h3 className="mb-2 font-semibold">{s.label}</h3>
          {s.type === "daily_feedback" ? (
            <DailyFeedback
              onSubmit={(text, files) => void uploadSection(s.type, false, files ?? null, text)}
            />
          ) : (
            <label className="flex flex-col gap-2 text-sm">
              <input
                type="file"
                multiple={s.multi}
                onChange={(e) => void uploadSection(s.type, s.multi, e.target.files)}
              />
            </label>
          )}
        </div>
      ))}
      <div>
        <h3 className="mb-2 font-semibold">History</h3>
        <ScheduleTable
          columns={[
            { key: "upload_type", label: "Type" },
            { key: "file_urls", label: "Files" },
            { key: "text_feedback", label: "Notes" },
            { key: "created_at", label: "When" },
          ]}
          rows={
            history.map((h) => ({
              ...h,
              file_urls: Array.isArray(h.file_urls) ? (h.file_urls as string[]).length : 0,
            })) as never
          }
        />
      </div>
    </div>
  );
}

function DailyFeedback({ onSubmit }: { onSubmit: (text: string, files: FileList | null) => void }) {
  const [text, setText] = useState("");
  const [inputKey, setInputKey] = useState(0);
  return (
    <div className="space-y-2">
      <textarea
        required
        className="w-full rounded border border-slate-300 bg-white p-2 text-sm dark:border-slate-600 dark:bg-slate-900"
        rows={3}
        value={text}
        onChange={(e) => setText(e.target.value)}
        placeholder="Morning / evening feedback (required)"
      />
      <input key={inputKey} type="file" id="daily-fb-file" />
      <Button
        variant="primary"
        onClick={() => {
          const el = document.getElementById("daily-fb-file") as HTMLInputElement | null;
          onSubmit(text, el?.files ?? null);
          setText("");
          setInputKey((k) => k + 1);
        }}
      >
        Submit
      </Button>
    </div>
  );
}
