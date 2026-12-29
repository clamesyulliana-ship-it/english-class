"use client";

import { useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, errorMessage } from "@/lib/api";
import { formatDateTime, statusLabel } from "@/lib/format";
import type { Payment, Statement, Student } from "@/lib/types";

export default function BillingPage() {
  const [statements, setStatements] = useState<Statement[]>([]);
  const [payments, setPayments] = useState<Payment[]>([]);
  const [students, setStudents] = useState<Student[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.all([
      api<Statement[]>("/statements"),
      api<Payment[]>("/payments"),
      api<{ items: Student[] }>("/students?size=100"),
    ])
      .then(([statementList, paymentList, studentPage]) => {
        setStatements(statementList);
        setPayments(paymentList);
        setStudents(studentPage.items);
      })
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  const studentName = (id: string) => students.find((student) => student.id === id)?.fullName || "Alumno";

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Cobros</h1>
        <p className="mt-1 text-sm text-slate-500">Liquidaciones y pagos registrados. EUR, USD y UYU no se mezclan.</p>
      </div>
      <PageState
        loading={loading}
        error={error}
        empty={!loading && statements.length === 0 && payments.length === 0}
        emptyText="Todavía no hay liquidaciones ni pagos."
      >
        <div className="grid gap-4 lg:grid-cols-2">
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Liquidaciones</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2">
              {statements.length === 0 ? <p className="text-sm text-slate-500">No hay liquidaciones.</p> : null}
              {statements.map((item) => (
                <div key={item.id} className="rounded-xl bg-slate-50 px-3 py-2 text-sm">
                  <div className="flex items-center justify-between">
                    <p className="font-medium">{studentName(item.studentId)}</p>
                    <Badge variant="secondary">{statusLabel(item.paymentStatus || item.status)}</Badge>
                  </div>
                  <p className="text-slate-500">
                    {item.period} · {item.currency} · deuda {item.debt ?? "—"}
                  </p>
                </div>
              ))}
            </CardContent>
          </Card>
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Pagos</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2">
              {payments.length === 0 ? <p className="text-sm text-slate-500">No hay pagos.</p> : null}
              {payments.map((item) => (
                <div key={item.id} className="rounded-xl bg-slate-50 px-3 py-2 text-sm">
                  <p className="font-medium">
                    {studentName(item.studentId)} · {item.amount} {item.currency}
                  </p>
                  <p className="text-slate-500">
                    {formatDateTime(item.paidAt)} · {item.method} · {statusLabel(item.status)}
                  </p>
                </div>
              ))}
            </CardContent>
          </Card>
        </div>
      </PageState>
    </div>
  );
}
