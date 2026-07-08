const base = () =>
  (process.env.NEXT_PUBLIC_QUARKUS_URL ?? "http://localhost:8080").replace(/\/$/, "");

export type SolverStatusPayload = {
  solverStatus: string;
  score: string;
};

export async function postSolveFromDb(): Promise<Response> {
  return fetch(`${base()}/sales-schedule/solve-from-db`, { method: "POST" });
}

export async function postSolve(): Promise<Response> {
  return fetch(`${base()}/sales-schedule/solve`, { method: "POST" });
}

export async function getSolverStatus(): Promise<SolverStatusPayload> {
  const res = await fetch(`${base()}/sales-schedule/status`, { cache: "no-store" });
  if (!res.ok) throw new Error(`status ${res.status}`);
  return res.json();
}

export async function getSolution(): Promise<unknown> {
  const res = await fetch(`${base()}/sales-schedule/solution`, { cache: "no-store" });
  if (!res.ok) throw new Error(`solution ${res.status}`);
  return res.json();
}

export async function putStop(): Promise<Response> {
  return fetch(`${base()}/sales-schedule/stop`, { method: "PUT" });
}

export function exportCsvUrl(): string {
  return `${base()}/sales-schedule/export-csv`;
}
