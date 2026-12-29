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

function CheckEmailForm() {
  const params = useSearchParams();
  const { t, locale } = useI18n();
  const [email, setEmail] = useState(params.get("email") || "");
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);

  async function resend(event: FormEvent) {
    event.preventDefault();
    setPending(true);
    setError(null);
    try {
      await api("/auth/resend-confirmation", {
        method: "POST",
        auth: false,
        body: { email },
      });
      setSent(true);
    } catch (err) {
      setError(err);
    } finally {
      setPending(false);
    }
  }

  return (
    <AuthShell title={t("auth.checkTitle")} subtitle={t("auth.checkSubtitle")}>
      <p className="text-sm text-slate-600">{t("auth.checkBody")}</p>
      <form className="mt-6 space-y-4" onSubmit={resend}>
        <div className="space-y-2">
          <Label htmlFor="email">{t("auth.accountEmail")}</Label>
          <Input id="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </div>
        {sent ? <p className="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700">{t("auth.resent")}</p> : null}
        {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{errorMessage(error, locale)}</p> : null}
        <Button type="submit" className="h-10 w-full" disabled={pending}>
          {pending ? t("auth.sending") : t("auth.resend")}
        </Button>
      </form>
      <p className="mt-4 text-sm">
        <Link href="/confirmar-correo" className="text-[#1a237e] hover:underline">
          {t("auth.haveCode")}
        </Link>
      </p>
    </AuthShell>
  );
}

export default function CheckEmailPage() {
  return (
    <Suspense fallback={<LoadingFallback />}>
      <CheckEmailForm />
    </Suspense>
  );
}

function LoadingFallback() {
  const { t } = useI18n();
  return <div className="p-8 text-sm text-slate-500">{t("state.loading")}</div>;
}
