"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { FormEvent, Suspense, useState } from "react";
import { AuthShell } from "@/components/auth-shell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";
import { useI18n } from "@/lib/i18n";

function AcceptForm() {
  const params = useSearchParams();
  const { t, locale } = useI18n();
  const [token, setToken] = useState(params.get("token") || "");
  const [displayName, setDisplayName] = useState("");
  const [password, setPassword] = useState("");
  const [done, setDone] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [localError, setLocalError] = useState(false);
  const [pending, setPending] = useState(false);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (password.length < 12) {
      setLocalError(true);
      setError(null);
      return;
    }
    setPending(true);
    setError(null);
    setLocalError(false);
    try {
      await api("/auth/accept-invitation", {
        method: "POST",
        auth: false,
        body: { token, password, displayName: displayName || undefined },
      });
      setDone(true);
    } catch (err) {
      setError(err);
    } finally {
      setPending(false);
    }
  }

  return (
    <AuthShell title={t("auth.inviteTitle")} subtitle={t("auth.inviteSubtitle")}>
      {done ? (
        <div className="space-y-4">
          <p className="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700">{t("auth.inviteOk")}</p>
          <Link href="/login" className="inline-flex h-10 w-full items-center justify-center rounded-lg bg-primary text-sm font-medium text-primary-foreground">
            {t("auth.signIn")}
          </Link>
        </div>
      ) : (
        <form className="space-y-4" onSubmit={onSubmit}>
          <div className="space-y-2">
            <Label htmlFor="token">{t("auth.token")}</Label>
            <Input id="token" value={token} onChange={(e) => setToken(e.target.value)} required />
          </div>
          <div className="space-y-2">
            <Label htmlFor="name">{t("auth.name")}</Label>
            <Input id="name" value={displayName} onChange={(e) => setDisplayName(e.target.value)} />
          </div>
          <div className="space-y-2">
            <Label htmlFor="password">{t("auth.password")}</Label>
            <Input id="password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} minLength={12} required />
          </div>
          {localError ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{t("auth.weakPassword")}</p> : null}
          {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{errorMessage(error, locale)}</p> : null}
          <Button type="submit" className="h-10 w-full" disabled={pending}>
            {pending ? t("auth.activating") : t("auth.activate")}
          </Button>
        </form>
      )}
    </AuthShell>
  );
}

function LoadingFallback() {
  const { t } = useI18n();
  return <div className="p-8 text-sm text-slate-500">{t("state.loading")}</div>;
}

export default function AcceptInvitationPage() {
  return (
    <Suspense fallback={<LoadingFallback />}>
      <AcceptForm />
    </Suspense>
  );
}
