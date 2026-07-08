/** Public Supabase settings (available on server and in the browser bundle). */
export function isSupabaseConfigured(): boolean {
  const url = process.env.NEXT_PUBLIC_SUPABASE_URL?.trim();
  const key = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY?.trim();
  return Boolean(url && key);
}

export function getPublicSupabaseConfig(): { url: string; anonKey: string } | null {
  const url = process.env.NEXT_PUBLIC_SUPABASE_URL?.trim();
  const anonKey = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY?.trim();
  if (!url || !anonKey) return null;
  return { url, anonKey };
}

/** Roles allowed when self-registering (admin is not self-service). */
export const SIGNUP_ROLES = ["dealer", "champion", "zd", "ch", "rsm", "asm"] as const;
export type SignupRole = (typeof SIGNUP_ROLES)[number];

export function normalizeSignupRole(value: string | undefined): SignupRole {
  const v = (value ?? "").trim().toLowerCase();
  return (SIGNUP_ROLES as readonly string[]).includes(v) ? (v as SignupRole) : "dealer";
}
