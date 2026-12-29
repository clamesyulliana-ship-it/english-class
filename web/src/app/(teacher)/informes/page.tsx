"use client";

import { FormEvent, useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";
import { currentPeriod } from "@/lib/format";

type MonthlyReport = {
  period: string;
  sessionsHeld: number;
  sessionsScheduled: number;
};

type AnnualReport = {
  year: number;
  months: MonthlyReport[];
};

export default function ReportsPage() {
  const [period, setPeriod] = useState(currentPeriod());
  const [year, setYear] = useState(String(new Date().getFullYear()));
  const [monthly, setMonthly] = useState<MonthlyReport | null>(null);
  const [annual, setAnnual] = useState<AnnualReport | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  async function load(event?: FormEvent) {
    event?.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const [month, yearReport] = await Promise.all([
        api<MonthlyReport>(`/reports/monthly?period=${encodeURIComponent(period)}`),
        api<AnnualReport>(`/reports/annual?year=${encodeURIComponent(year)}`),
      ]);
      setMonthly(month);
      setAnnual(yearReport);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Informes</h1>
        <p className="mt-1 text-sm text-slate-500">El informe mensual cuenta cada clase cerrada una sola vez.</p>
      </div>
      <form className="grid gap-3 rounded-2xl bg-white p-4 shadow-sm sm:grid-cols-[1fr_1fr_auto]" onSubmit={load}>
        <div className="space-y-2">
          <Label htmlFor="period">Mes</Label>
          <Input id="period" value={period} onChange={(e) => setPeriod(e.target.value)} placeholder="2026-12" />
        </div>
        <div className="space-y-2">
          <Label htmlFor="year">Año</Label>
          <Input id="year" value={year} onChange={(e) => setYear(e.target.value)} />
        </div>
        <div className="flex items-end">
          <Button type="submit">Consultar</Button>
        </div>
      </form>
      <PageState loading={loading} error={error} empty={!monthly && !annual} emptyText="No hay informe para ese período.">
        <div className="grid gap-4 md:grid-cols-2">
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Mensual {monthly?.period}</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2 text-sm text-slate-600">
              <p>Clases dictadas: {monthly?.sessionsHeld ?? "—"}</p>
              <p>Clases programadas: {monthly?.sessionsScheduled ?? "—"}</p>
            </CardContent>
          </Card>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Anual {year}</CardTitle>
            </CardHeader>
            <CardContent className="space-y-1 text-sm text-slate-600">
              {(annual?.months || []).map((month) => (
                <p key={month.period}>
                  {month.period}: {month.sessionsHeld} dictadas, {month.sessionsScheduled} programadas
                </p>
              ))}
            </CardContent>
          </Card>
        </div>
      </PageState>
    </div>
  );
}
