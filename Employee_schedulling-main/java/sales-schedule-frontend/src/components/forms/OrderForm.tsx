"use client";

import { useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { Button } from "@/components/ui/button";

type Line = { product: string; qty: string; notes: string };

export function OrderForm({ dealerId }: { dealerId: string }) {
  const supabase = createClient();
  const [lines, setLines] = useState<Line[]>([{ product: "", qty: "", notes: "" }]);
  const [msg, setMsg] = useState<string | null>(null);

  async function submit() {
    setMsg(null);
    const items = lines
      .filter((l) => l.product.trim())
      .map((l) => ({ product: l.product, qty: Number(l.qty) || 0, notes: l.notes }));
    const { error } = await supabase.from("dealer_orders").insert({
      dealer_id: dealerId,
      items,
    });
    if (error) setMsg(error.message);
    else {
      setMsg("Order submitted");
      setLines([{ product: "", qty: "", notes: "" }]);
    }
  }

  return (
    <div className="space-y-3 rounded-xl border border-slate-200 bg-[var(--card)] p-4 dark:border-slate-700">
      <h3 className="font-semibold">Daily order</h3>
      {lines.map((l, i) => (
        <div key={i} className="grid gap-2 sm:grid-cols-3">
          <input
            className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
            placeholder="Product"
            value={l.product}
            onChange={(e) => {
              const n = [...lines];
              n[i] = { ...n[i], product: e.target.value };
              setLines(n);
            }}
          />
          <input
            className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
            placeholder="Qty"
            value={l.qty}
            onChange={(e) => {
              const n = [...lines];
              n[i] = { ...n[i], qty: e.target.value };
              setLines(n);
            }}
          />
          <input
            className="rounded border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-600 dark:bg-slate-900"
            placeholder="Notes"
            value={l.notes}
            onChange={(e) => {
              const n = [...lines];
              n[i] = { ...n[i], notes: e.target.value };
              setLines(n);
            }}
          />
        </div>
      ))}
      <Button variant="secondary" onClick={() => setLines([...lines, { product: "", qty: "", notes: "" }])}>
        Add row
      </Button>
      <Button variant="primary" onClick={() => void submit()}>
        Submit order
      </Button>
      {msg && <p className="text-sm">{msg}</p>}
    </div>
  );
}
