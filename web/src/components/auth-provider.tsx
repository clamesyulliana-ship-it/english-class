"use client";

import { createContext, useContext, useEffect, useMemo, useState } from "react";
import { api, getAccessToken, refreshSession, setAccessToken } from "@/lib/api";
import type { Me } from "@/lib/types";

type AuthContextValue = {
  me: Me | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<Me>;
  logout: () => Promise<void>;
  reload: () => Promise<void>;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [me, setMe] = useState<Me | null>(null);
  const [loading, setLoading] = useState(true);

  async function loadMe() {
    const profile = await api<Me>("/me");
    setMe(profile);
    return profile;
  }

  useEffect(() => {
    let cancelled = false;
    (async () => {
      try {
        if (!getAccessToken()) {
          await refreshSession();
        }
        if (getAccessToken()) {
          const profile = await api<Me>("/me");
          if (!cancelled) setMe(profile);
        }
      } catch {
        if (!cancelled) setMe(null);
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      me,
      loading,
      async login(email, password) {
        const result = await api<{ accessToken: string }>("/auth/login", {
          method: "POST",
          auth: false,
          body: { email, password },
        });
        setAccessToken(result.accessToken);
        return loadMe();
      },
      async logout() {
        try {
          const csrf = await fetch("/api/v1/auth/csrf", { credentials: "include" });
          const body = csrf.ok ? ((await csrf.json()) as { token?: string; headerName?: string }) : {};
          await fetch("/api/v1/auth/logout", {
            method: "POST",
            credentials: "include",
            headers: body.token ? { [body.headerName || "X-XSRF-TOKEN"]: body.token } : {},
          });
        } catch {
          // The local session is cleared even if the cookie logout cannot run.
        }
        setAccessToken(null);
        setMe(null);
      },
      async reload() {
        await loadMe();
      },
    }),
    [me, loading],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth");
  return value;
}

export function isTeacher(me: Me | null) {
  return Boolean(me?.roles?.includes("TEACHER") || me?.roles?.includes("ADMIN"));
}
