"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useAuth } from "@/components/auth-provider";
import { PageState } from "@/components/page-state";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, errorMessage } from "@/lib/api";
import { formatDate, formatTime, greeting, statusLabel, upcomingRange } from "@/lib/format";
import type { Group, Page, SessionItem, Student } from "@/lib/types";

export default function DashboardPage() {
  const { me } = useAuth();
  const [sessions, setSessions] = useState<SessionItem[]>([]);
  const [groups, setGroups] = useState<Group[]>([]);
  const [students, setStudents] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const range = upcomingRange(14);
    Promise.all([
      api<Page<SessionItem>>(`/sessions?from=${encodeURIComponent(range.from)}&to=${encodeURIComponent(range.to)}&size=20`),
      api<Group[]>("/groups"),
      api<Page<Student>>("/students?size=1"),
    ])
      .then(([agenda, groupList, studentPage]) => {
        setSessions(agenda.items);
        setGroups(groupList);
        setStudents(studentPage.totalElements);
      })
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  const groupName = (id: string) => groups.find((group) => group.id === id)?.name || "Grupo";

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-slate-800">{greeting(me?.displayName)}</h1>
        <p className="mt-1 text-sm text-slate-500">Estas son las próximas clases, en hora de Montevideo.</p>
      </div>
      <div className="grid gap-4 md:grid-cols-3">
        <Card className="shadow-sm">
          <CardHeader>
            <CardTitle className="text-sm text-slate-500">Próximas clases</CardTitle>
          </CardHeader>
          <CardContent className="text-3xl font-semibold">{loading ? "…" : sessions.length}</CardContent>
        </Card>
        <Card className="shadow-sm">
          <CardHeader>
            <CardTitle className="text-sm text-slate-500">Alumnos</CardTitle>
          </CardHeader>
          <CardContent className="text-3xl font-semibold">{loading ? "…" : students}</CardContent>
        </Card>
        <Card className="shadow-sm">
          <CardHeader>
            <CardTitle className="text-sm text-slate-500">Grupos</CardTitle>
          </CardHeader>
          <CardContent className="text-3xl font-semibold">{loading ? "…" : groups.length}</CardContent>
        </Card>
      </div>
      <Card className="shadow-sm">
        <CardHeader className="flex flex-row items-center justify-between">
          <CardTitle>Agenda de los próximos 14 días</CardTitle>
          <Link href="/calendario" className="text-sm text-[#1a237e] hover:underline">
            Ver calendario
          </Link>
        </CardHeader>
        <CardContent>
          <PageState loading={loading} error={error} empty={!loading && sessions.length === 0} emptyText="No hay clases programadas en los próximos 14 días.">
            <ul className="divide-y divide-slate-100">
              {sessions.map((session) => (
                <li key={session.id} className="flex flex-col gap-1 py-3 sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <p className="font-medium text-slate-800">{groupName(session.groupId)}</p>
                    <p className="text-sm text-slate-500">
                      {formatDate(session.startsAt)} · {formatTime(session.startsAt)}–{formatTime(session.endsAt)}
                    </p>
                  </div>
                  <Badge variant="secondary">{statusLabel(session.status)}</Badge>
                </li>
              ))}
            </ul>
          </PageState>
        </CardContent>
      </Card>
    </div>
  );
}
