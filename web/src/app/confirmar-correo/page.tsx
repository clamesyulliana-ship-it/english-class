"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { FormEvent, Suspense, useEffect, useRef, useState } from "react";
import { AuthShell } from "@/components/auth-shell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";
import { useI18n } from "@/lib/i18n";

function ConfirmEmailForm() {
  const params = useSearchParams();
  const { t, locale } = useI18n();
  const initial = params.get("token") || "";
  const [token, setToken] = useState(initial);
  const [status, setStatus] = useState<"idle" | "ok" | "error">("idle");
  const [error, setError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const started = useRef(false);

  async function confirm(value: string) {
    setPending(true);
    setError(null);
    try {
      await api("/auth/confirm-email", { method: "POST", auth: false, body: { token: value } });
      setStatus("ok");
    } catch (err) {
      setStatus("error");
      setError(err);
    } finally {
      setPending(false);
    }
  }

  useEffect(() => {
    if (initial && !started.current) {
      started.current = true;
      void confirm(initial);
    }
    // Confirm once when the email link includes the token.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [initial]);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    await confirm(token);
  }

  return (
    <AuthShell title={t("auth.confirmTitle")} subtitle={t("auth.confirmSubtitle")}>
      {status === "ok" ? (
        <div className="space-y-4">
          <p className="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700">{t("auth.confirmOk")}</p>
          <Link href="/login" className="inline-flex h-10 w-full items-center justify-center rounded-lg bg-primary text-sm font-medium text-primary-foreground">
            {t("auth.goLogin")}
          </Link>
        </div>
      ) : (
        <form className="space-y-4" onSubmit={onSubmit}>
          <div className="space-y-2">
            <Label htmlFor="token">{t("auth.confirmToken")}</Label>
            <Input id="token" value={token} onChange={(e) => setToken(e.target.value)} required />
          </div>
          {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{errorMessage(error, locale)}</p> : null}
          <Button type="submit" className="h-10 w-full" disabled={pending}>
            {pending ? t("auth.confirming") : t("auth.confirm")}
          </Button>
          <Link href="/registro/revisar-correo" className="block text-center text-sm text-[#1a237e] hover:underline">
            {t("auth.resendLink")}
          </Link>
        </form>
      )}
    </AuthShell>
  );
}

function LoadingFallback() {
  const { t } = useI18n();
  return <div className="p-8 text-sm text-slate-500">{t("state.loading")}</div>;
}

export default function ConfirmEmailPage() {
  return (
    <Suspense fallback={<LoadingFallback />}>
      <ConfirmEmailForm />
    </Suspense>
  );
}
