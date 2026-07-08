"use client";

import { Td, Th, Table } from "@/components/ui/table";

type Row = Record<string, string | number | null | undefined>;

export function ScheduleTable({ columns, rows }: { columns: { key: string; label: string }[]; rows: Row[] }) {
  return (
    <Table>
      <thead>
        <tr>
          {columns.map((c) => (
            <Th key={c.key}>{c.label}</Th>
          ))}
        </tr>
      </thead>
      <tbody className="divide-y divide-slate-200 dark:divide-slate-700">
        {rows.map((r, i) => (
          <tr key={i}>
            {columns.map((c) => (
              <Td key={c.key}>{String(r[c.key] ?? "")}</Td>
            ))}
          </tr>
        ))}
      </tbody>
    </Table>
  );
}
