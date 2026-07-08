import { createBrowserClient } from "@supabase/ssr";
import type { SupabaseClient } from "@supabase/supabase-js";
import { getPublicSupabaseConfig } from "@/lib/supabase/env";

let browserClient: SupabaseClient | null = null;

/**
 * Browser Supabase client (singleton). Throws if env is missing — use only when
 * `isSupabaseConfigured()` is true (e.g. after `/welcome` gate on the login page).
 */
export function createClient(): SupabaseClient {
  const cfg = getPublicSupabaseConfig();
  if (!cfg) {
    throw new Error(
      "Supabase is not configured. Add NEXT_PUBLIC_SUPABASE_URL and NEXT_PUBLIC_SUPABASE_ANON_KEY to .env.local (see /welcome).",
    );
  }
  if (!browserClient) {
    browserClient = createBrowserClient(cfg.url, cfg.anonKey);
  }
  return browserClient;
}
