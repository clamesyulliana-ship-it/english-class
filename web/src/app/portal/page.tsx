"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { isTeacher, useAuth } from "@/components/auth-provider";
import { PageState } from "@/components/page-state";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, errorMessage } from "@/lib/api";
import { formatDateTime, statusLabel, upcomingRange } from "@/lib/format";
import type { Makeup, Page, Payment, SessionItem, Statement } from "@/lib/types";

export default function PortalPage() {
  const { me, loading: authLoading, logout } = useAuth();
  const router = useRouter();
  const [sessions, setSessions] = useState<SessionItem[]>([]);
  const [statements, setStatements] = useState<Statement[]>([]);
  const [payments, setPayments] = useState<Payment[]>([]);
  const [makeups, setMakeups] = useState<Makeup[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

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
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, [authLoading, me, router]);

  async function onLogout() {
    await logout();
    router.replace("/login");
  }

  if (authLoading || !me || isTeacher(me)) {
    return <div className="flex min-h-screen items-center justify-center text-slate-500">Cargando el portal…</div>;
  }

  return (
    <div className="min-h-screen bg-[#f0f2f5]">
      <header className="flex items-center justify-between bg-[#1a237e] px-4 py-4 text-white">
        <div>
          <p className="text-xs tracking-[0.18em] text-blue-200">PORTAL DEL ALUMNO</p>
          <p className="font-semibold">{me.displayName}</p>
        </div>
        <Button variant="secondary" onClick={onLogout}>
          Cerrar sesión
        </Button>
      </header>
      <main className="mx-auto grid max-w-5xl gap-4 px-4 py-6 md:grid-cols-2">
        <PageState loading={loading} error={error}>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Mis clases</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm">
              {sessions.length === 0 ? <p className="text-slate-500">No tenés clases en los próximos 30 días.</p> : null}
              {sessions.map((session) => (
                <p key={session.id}>
                  {formatDateTime(session.startsAt)} · {statusLabel(session.status)}
                </p>
              ))}
            </CardContent>
          </Card>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Liquidaciones</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm">
              {statements.length === 0 ? <p className="text-slate-500">No hay liquidaciones.</p> : null}
              {statements.map((item) => (
                <p key={item.id}>
                  {item.period} · {item.currency} · {statusLabel(item.paymentStatus || item.status)}
                </p>
              ))}
            </CardContent>
          </Card>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Pagos</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm">
              {payments.length === 0 ? <p className="text-slate-500">No hay pagos registrados.</p> : null}
              {payments.map((item) => (
                <p key={item.id}>
                  {item.amount} {item.currency} · {formatDateTime(item.paidAt)}
                </p>
              ))}
            </CardContent>
          </Card>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Recuperaciones</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm">
              {makeups.length === 0 ? <p className="text-slate-500">No tenés clases para recuperar.</p> : null}
              {makeups.map((item) => (
                <p key={item.id}>
                  {item.durationMinutes} min · {statusLabel(item.status)}
                </p>
              ))}
            </CardContent>
          </Card>
        </PageState>
      </main>
    </div>
  );
}
