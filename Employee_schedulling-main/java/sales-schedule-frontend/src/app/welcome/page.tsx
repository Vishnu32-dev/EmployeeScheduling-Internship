import Link from "next/link";

export default function WelcomePage() {
  return (
    <div className="mx-auto flex min-h-screen max-w-lg flex-col justify-center gap-4 p-6">
      <h1 className="text-2xl font-semibold text-slate-900 dark:text-slate-50">Configure Supabase</h1>
      <p className="text-slate-600 dark:text-slate-300">
        This app needs your Supabase project URL and anon key before it can sign you in or load dashboards.
      </p>
      <ol className="list-decimal space-y-2 pl-5 text-sm text-slate-700 dark:text-slate-200">
        <li>
          Copy <code className="rounded bg-black/5 px-1 dark:bg-white/10">.env.example</code> to{" "}
          <code className="rounded bg-black/5 px-1 dark:bg-white/10">.env.local</code> in{" "}
          <code className="rounded bg-black/5 px-1 dark:bg-white/10">sales-schedule-frontend</code>.
        </li>
        <li>
          Set <code className="rounded bg-black/5 px-1 dark:bg-white/10">NEXT_PUBLIC_SUPABASE_URL</code> and{" "}
          <code className="rounded bg-black/5 px-1 dark:bg-white/10">NEXT_PUBLIC_SUPABASE_ANON_KEY</code> from the
          Supabase dashboard → Project Settings → API.
        </li>
        <li>
          Run SQL migrations in <code className="rounded bg-black/5 px-1 dark:bg-white/10">supabase/migrations/</code>{" "}
          (including <code className="rounded bg-black/5 px-1 dark:bg-white/10">002_auth_profile_trigger.sql</code> for
          automatic profiles on sign-up).
        </li>
        <li>Restart <code className="rounded bg-black/5 px-1 dark:bg-white/10">npm run dev</code>.</li>
      </ol>
      <p className="text-sm text-slate-500">
        Then use <Link href="/login">Sign in / Sign up</Link> — anyone can create an account first, then sign in.
      </p>
    </div>
  );
}
