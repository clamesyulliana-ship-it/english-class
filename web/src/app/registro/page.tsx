"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { FormEvent, useState } from "react";
import { AuthShell } from "@/components/auth-shell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";
import { useI18n } from "@/lib/i18n";

export default function RegisterPage() {
  const router = useRouter();
  const { t, locale } = useI18n();
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [timezone, setTimezone] = useState("America/Montevideo");
  const [error, setError] = useState<unknown>(null);
  const [localError, setLocalError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (password.length < 12) {
      setLocalError("auth.weakPassword");
      setError(null);
      return;
    }
    setPending(true);
    setError(null);
    setLocalError(null);
    try {
      await api("/auth/register", {
        method: "POST",
        auth: false,
        body: { email, password, displayName, timezone: timezone || undefined },
      });
      router.push(`/registro/revisar-correo?email=${encodeURIComponent(email)}`);
    } catch (err) {
      setError(err);
    } finally {
      setPending(false);
    }
  }

  return (
    <AuthShell title={t("auth.registerTitle")} subtitle={t("auth.registerSubtitle")}>
      <form className="space-y-4" onSubmit={onSubmit}>
        <div className="space-y-2">
          <Label htmlFor="name">{t("auth.name")}</Label>
          <Input id="name" value={displayName} onChange={(e) => setDisplayName(e.target.value)} required />
        </div>
        <div className="space-y-2">
          <Label htmlFor="email">{t("auth.email")}</Label>
          <Input id="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </div>
        <div className="space-y-2">
          <Label htmlFor="password">{t("auth.password")}</Label>
          <Input id="password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} minLength={12} required />
          <p className="text-xs text-slate-500">{t("auth.passwordMin")}</p>
        </div>
        <div className="space-y-2">
          <Label htmlFor="timezone">{t("auth.timezone")}</Label>
          <Input id="timezone" value={timezone} onChange={(e) => setTimezone(e.target.value)} placeholder="America/Montevideo" />
          <p className="text-xs text-slate-500">{t("auth.timezoneHint")}</p>
        </div>
        {localError ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{t(localError)}</p> : null}
        {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{errorMessage(error, locale)}</p> : null}
        <Button type="submit" className="h-10 w-full" disabled={pending}>
          {pending ? t("auth.creating") : t("auth.register")}
        </Button>
      </form>
      <p className="mt-4 text-sm text-slate-600">
        {t("auth.haveAccount")}{" "}
        <Link href="/login" className="font-medium text-[#1a237e] hover:underline">
          {t("auth.signIn")}
        </Link>
      </p>
    </AuthShell>
  );
}
