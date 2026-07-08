import { createServerClient } from "@supabase/ssr";
import { NextResponse, type NextRequest } from "next/server";
import { getPublicSupabaseConfig } from "@/lib/supabase/env";

export async function updateSession(request: NextRequest) {
  const cfg = getPublicSupabaseConfig();
  if (!cfg) {
    return NextResponse.next({ request });
  }

  let supabaseResponse = NextResponse.next({ request });

  const supabase = createServerClient(cfg.url, cfg.anonKey, {
      cookies: {
        getAll() {
          return request.cookies.getAll();
        },
        setAll(cookiesToSet) {
          cookiesToSet.forEach(({ name, value }) =>
            request.cookies.set(name, value),
          );
          supabaseResponse = NextResponse.next({ request });
          cookiesToSet.forEach(({ name, value, options }) =>
            supabaseResponse.cookies.set(name, value, options),
          );
        },
      },
    },
  );

  const {
    data: { user },
  } = await supabase.auth.getUser();

  const path = request.nextUrl.pathname;
  const isLogin = path.startsWith("/login");
  const isDashboard = path.startsWith("/dashboard");

  if (!user && isDashboard) {
    const u = request.nextUrl.clone();
    u.pathname = "/login";
    return NextResponse.redirect(u);
  }

  if (user && isDashboard) {
    const { data: profile } = await supabase
      .from("profiles")
      .select("role")
      .eq("id", user.id)
      .maybeSingle();

    const role = profile?.role as string | undefined;

    if (path === "/dashboard" || path === "/dashboard/") {
      const u = request.nextUrl.clone();
      u.pathname = role ? `/dashboard/${role}` : "/login";
      return NextResponse.redirect(u);
    }

    const allowedPrefix = role ? `/dashboard/${role}` : null;

    if (!role || !allowedPrefix || !path.startsWith(allowedPrefix)) {
      const u = request.nextUrl.clone();
      u.pathname = role ? `/dashboard/${role}` : "/login";
      return NextResponse.redirect(u);
    }
  }

  if (user && isLogin) {
    const { data: profile } = await supabase
      .from("profiles")
      .select("role")
      .eq("id", user.id)
      .maybeSingle();
    if (profile?.role) {
      const u = request.nextUrl.clone();
      u.pathname = `/dashboard/${profile.role}`;
      return NextResponse.redirect(u);
    }
  }

  return supabaseResponse;
}
