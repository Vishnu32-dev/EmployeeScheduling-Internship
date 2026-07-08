"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { createClient } from "@/lib/supabase/client";
import { isSupabaseConfigured, normalizeSignupRole, SIGNUP_ROLES } from "@/lib/supabase/env";
import { Button } from "@/components/ui/button";
import { ThemeToggle } from "@/components/theme-toggle";
import type { User } from "@supabase/supabase-js";

type Mode = "signin" | "signup";

async function waitForProfile(
  supabase: ReturnType<typeof createClient>,
  userId: string,
  attempts = 8,
): Promise<{ role: string } | null> {
  for (let i = 0; i < attempts; i++) {
    const { data } = await supabase.from("profiles").select("role").eq("id", userId).maybeSingle();
    if (data?.role) return data as { role: string };
    await new Promise((r) => setTimeout(r, 250));
  }
  return null;
}

async function ensureProfileRow(
  supabase: ReturnType<typeof createClient>,
  user: User,
  opts: { name: string; role: string; roleId: string },
) {
  const { data: existing } = await supabase.from("profiles").select("role").eq("id", user.id).maybeSingle();
  if (existing?.role) return existing.role as string;

  const role = normalizeSignupRole(opts.role);
  const role_id = opts.roleId.trim() || user.id;
  const name = opts.name.trim() || user.email?.split("@")[0] || "User";
  const { error } = await supabase.from("profiles").insert({
    id: user.id,
    role,
    role_id,
    name,
    email: user.email ?? "",
  });
  if (error && !error.message.includes("duplicate")) {
    throw error;
  }
  const waited = await waitForProfile(supabase, user.id, 4);
  return waited?.role ?? role;
}

export default function LoginPage() {
  const router = useRouter();
  const [mode, setMode] = useState<Mode>("signin");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [signupRole, setSignupRole] = useState<string>("dealer");
  const [roleId, setRoleId] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);

  if (!isSupabaseConfigured()) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center bg-[var(--background)] p-4">
        <div className="absolute right-4 top-4">
          <ThemeToggle />
        </div>
        <div className="w-full max-w-md space-y-4 rounded-2xl border border-slate-200 bg-[var(--card)] p-6 dark:border-slate-700">
          <h1 className="text-xl font-semibold">Supabase not configured</h1>
          <p className="text-sm text-slate-600 dark:text-slate-300">
            Add <code className="rounded bg-black/5 px-1 dark:bg-white/10">NEXT_PUBLIC_SUPABASE_URL</code> and{" "}
            <code className="rounded bg-black/5 px-1 dark:bg-white/10">NEXT_PUBLIC_SUPABASE_ANON_KEY</code> to{" "}
            <code className="rounded bg-black/5 px-1 dark:bg-white/10">.env.local</code>, then restart the dev server.
          </p>
          <Link href="/welcome" className="text-sm font-medium text-[var(--dusty)] underline">
            Open setup instructions
          </Link>
        </div>
      </div>
    );
  }

  async function redirectToDashboard(supabase: ReturnType<typeof createClient>, userId: string) {
    const profile = await waitForProfile(supabase, userId);
    const role = profile?.role;
    if (!role) {
      setError("Profile was not created. Run migration 002 (auth trigger) or ensure RLS allows profile insert.");
      return;
    }
    router.push(`/dashboard/${role}`);
    router.refresh();
  }

  async function onSignIn(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setInfo(null);
    const supabase = createClient();
    const { error: signErr } = await supabase.auth.signInWithPassword({ email, password });
    if (signErr) {
      setError(signErr.message);
      return;
    }
    const {
      data: { user },
    } = await supabase.auth.getUser();
    if (!user) {
      setError("No user session");
      return;
    }
    let { data: profile } = await supabase.from("profiles").select("role").eq("id", user.id).maybeSingle();
    if (!profile?.role) {
      const ensuredRole = await ensureProfileRow(supabase, user, {
        name: displayName || email.split("@")[0] || "User",
        role: "dealer",
        roleId: user.id,
      });
      profile = { role: ensuredRole };
    }
    if (!profile?.role) {
      setError("Could not load profile.");
      return;
    }
    await redirectToDashboard(supabase, user.id);
  }

  async function onSignUp(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setInfo(null);
    const supabase = createClient();
    const role = normalizeSignupRole(signupRole);
    const { data, error: signErr } = await supabase.auth.signUp({
      email,
      password,
      options: {
        data: {
          name: displayName.trim() || email.split("@")[0] || "User",
          role,
          role_id: roleId.trim() || undefined,
        },
      },
    });
    if (signErr) {
      setError(signErr.message);
      return;
    }
    if (data.user && !data.session) {
      setInfo("Check your email to confirm your account, then return here to sign in.");
      return;
    }
    if (!data.session?.user) {
      setError("Sign up did not return a session. Enable email confirmations off for dev, or confirm email first.");
      return;
    }
    const user = data.session.user;
    let { data: profile } = await supabase.from("profiles").select("role").eq("id", user.id).maybeSingle();
    if (!profile?.role) {
      const r = await ensureProfileRow(supabase, user, {
        name: displayName.trim() || email.split("@")[0] || "User",
        role,
        roleId: roleId.trim() || user.id,
      });
      profile = { role: r };
    }
    if (!profile?.role) {
      setError("Profile missing after sign up.");
      return;
    }
    await redirectToDashboard(supabase, user.id);
  }

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-[var(--background)] p-4">
      <div className="absolute right-4 top-4">
        <ThemeToggle />
      </div>
      <div className="w-full max-w-md space-y-4 rounded-2xl border border-slate-200 bg-[var(--card)] p-6 shadow-sm dark:border-slate-700">
        <div className="flex gap-2 rounded-lg bg-black/5 p-1 dark:bg-white/10">
          <button
            type="button"
            className={`flex-1 rounded-md py-2 text-sm font-medium ${
              mode === "signin" ? "bg-[var(--sage)] text-white" : "text-slate-600 dark:text-slate-300"
            }`}
            onClick={() => setMode("signin")}
          >
            Sign in
          </button>
          <button
            type="button"
            className={`flex-1 rounded-md py-2 text-sm font-medium ${
              mode === "signup" ? "bg-[var(--sage)] text-white" : "text-slate-600 dark:text-slate-300"
            }`}
            onClick={() => setMode("signup")}
          >
            Sign up
          </button>
        </div>

        <form onSubmit={mode === "signin" ? (e) => void onSignIn(e) : (e) => void onSignUp(e)} className="space-y-4">
          <h1 className="text-xl font-semibold">{mode === "signin" ? "Sign in" : "Create account"}</h1>

          <label className="block text-sm">
            <span className="text-slate-600 dark:text-slate-300">Email</span>
            <input
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-600 dark:bg-slate-900"
              type="email"
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />
          </label>
          <label className="block text-sm">
            <span className="text-slate-600 dark:text-slate-300">Password</span>
            <input
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-600 dark:bg-slate-900"
              type="password"
              autoComplete={mode === "signin" ? "current-password" : "new-password"}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              minLength={6}
            />
          </label>

          {mode === "signup" && (
            <>
              <label className="block text-sm">
                <span className="text-slate-600 dark:text-slate-300">Display name</span>
                <input
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-600 dark:bg-slate-900"
                  value={displayName}
                  onChange={(e) => setDisplayName(e.target.value)}
                  placeholder="Your name"
                />
              </label>
              <label className="block text-sm">
                <span className="text-slate-600 dark:text-slate-300">Role (for routing)</span>
                <select
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-600 dark:bg-slate-900"
                  value={signupRole}
                  onChange={(e) => setSignupRole(e.target.value)}
                >
                  {SIGNUP_ROLES.map((r) => (
                    <option key={r} value={r}>
                      {r}
                    </option>
                  ))}
                </select>
              </label>
              <label className="block text-sm">
                <span className="text-slate-600 dark:text-slate-300">Business id (optional)</span>
                <input
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 dark:border-slate-600 dark:bg-slate-900"
                  value={roleId}
                  onChange={(e) => setRoleId(e.target.value)}
                  placeholder="e.g. dealer_id, asm_id — defaults to your user id"
                />
              </label>
            </>
          )}

          {error && <p className="text-sm text-rose-600">{error}</p>}
          {info && <p className="text-sm text-emerald-700 dark:text-emerald-300">{info}</p>}

          <Button variant="primary" className="w-full" type="submit">
            {mode === "signin" ? "Sign in" : "Create account"}
          </Button>
        </form>

        <p className="text-center text-xs text-slate-500">
          <Link href="/">Home</Link>
          {" · "}
          <Link href="/welcome">Setup</Link>
        </p>
      </div>
    </div>
  );
}
