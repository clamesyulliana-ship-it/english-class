"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { isTeacher, useAuth } from "@/components/auth-provider";
import { LanguageSwitch } from "@/components/language-switch";
import { PageState } from "@/components/page-state";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, errorMessage } from "@/lib/api";
import { formatDateTime, statusLabel, upcomingRange } from "@/lib/format";
import { useI18n } from "@/lib/i18n";
import type { Makeup, Page, Payment, SessionItem, Statement } from "@/lib/types";

export default function PortalPage() {
  const { me, loading: authLoading, logout } = useAuth();
  const { t, locale } = useI18n();
  const router = useRouter();
  const [sessions, setSessions] = useState<SessionItem[]>([]);
  const [statements, setStatements] = useState<Statement[]>([]);
  const [payments, setPayments] = useState<Payment[]>([]);
  const [makeups, setMakeups] = useState<Makeup[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  useEffect(() => {
    if (authLoading) return;
    if (!me) {
      router.replace("/login");
      return;
    }
    if (isTeacher(me)) {
      router.replace("/inicio");
      return;
    }
    const range = upcomingRange(30);
    Promise.all([
      api<Page<SessionItem>>(`/me/sessions?from=${encodeURIComponent(range.from)}&to=${encodeURIComponent(range.to)}&size=50`),
      api<Statement[]>("/me/statements"),
      api<Payment[]>("/me/payments"),
      api<Makeup[]>("/me/makeup-entitlements"),
    ])
      .then(([agenda, statementList, paymentList, makeupList]) => {
        setSessions(agenda.items);
        setStatements(statementList);
        setPayments(paymentList);
        setMakeups(makeupList);
      })
      .catch((err) => setError(err))
      .finally(() => setLoading(false));
  }, [authLoading, me, router]);

  async function onLogout() {
    await logout();
    router.replace("/login");
  }

  if (authLoading || !me || isTeacher(me)) {
    return <div className="flex min-h-screen items-center justify-center text-slate-500">{t("state.loadingPortal")}</div>;
  }

  return (
    <div className="min-h-screen bg-[#f0f2f5]">
      <header className="flex items-center justify-between bg-[#1a237e] px-4 py-4 text-white">
        <div>
          <p className="text-xs tracking-[0.18em] text-blue-200">{t("portal.kicker")}</p>
          <p className="font-semibold">{me.displayName}</p>
        </div>
        <div className="flex items-center gap-3">
          <LanguageSwitch tone="dark" />
          <Button variant="secondary" onClick={onLogout}>
            {t("nav.logout")}
          </Button>
        </div>
      </header>
      <main className="mx-auto grid max-w-5xl gap-4 px-4 py-6 md:grid-cols-2">
        <PageState loading={loading} error={error ? errorMessage(error, locale) : null}>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>{t("portal.classes")}</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm">
              {sessions.length === 0 ? <p className="text-slate-500">{t("portal.noClasses")}</p> : null}
              {sessions.map((session) => (
                <p key={session.id}>
                  {formatDateTime(session.startsAt, locale)} · {statusLabel(session.status, locale)}
                </p>
              ))}
            </CardContent>
          </Card>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>{t("portal.statements")}</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm">
              {statements.length === 0 ? <p className="text-slate-500">{t("portal.noStatements")}</p> : null}
              {statements.map((item) => (
                <p key={item.id}>
                  {item.period} · {item.currency} · {statusLabel(item.paymentStatus || item.status, locale)}
                </p>
              ))}
            </CardContent>
          </Card>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>{t("portal.payments")}</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm">
              {payments.length === 0 ? <p className="text-slate-500">{t("portal.noPayments")}</p> : null}
              {payments.map((item) => (
                <p key={item.id}>
                  {item.amount} {item.currency} · {formatDateTime(item.paidAt, locale)}
                </p>
              ))}
            </CardContent>
          </Card>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>{t("portal.makeups")}</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm">
              {makeups.length === 0 ? <p className="text-slate-500">{t("portal.noMakeups")}</p> : null}
              {makeups.map((item) => (
                <p key={item.id}>
                  {item.durationMinutes} {t("att.minutes")} · {statusLabel(item.status, locale)}
                </p>
              ))}
            </CardContent>
          </Card>
        </PageState>
      </main>
    </div>
  );
}
