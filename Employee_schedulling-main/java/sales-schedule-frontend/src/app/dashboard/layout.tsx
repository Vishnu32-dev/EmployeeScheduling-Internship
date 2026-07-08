import { createClient } from "@/lib/supabase/server";
import { DashboardNav } from "@/components/DashboardNav";

export const dynamic = "force-dynamic";

export default async function DashboardLayout({ children }: { children: React.ReactNode }) {
  const supabase = await createClient();
  const {
    data: { user },
  } = await supabase.auth.getUser();
  const { data: profile } = await supabase
    .from("profiles")
    .select("email,name")
    .eq("id", user?.id ?? "")
    .maybeSingle();

  return (
    <div className="flex min-h-screen flex-col">
      <DashboardNav title="Sales force scheduling" email={profile?.email ?? user?.email} />
      <main className="mx-auto w-full max-w-6xl flex-1 p-4">{children}</main>
    </div>
  );
}
