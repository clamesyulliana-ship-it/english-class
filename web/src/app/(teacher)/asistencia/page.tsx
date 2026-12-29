"use client";

import { useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, errorMessage } from "@/lib/api";
import { formatDateTime, statusLabel, upcomingRange } from "@/lib/format";
import type { Group, Makeup, Page, SessionItem } from "@/lib/types";

export default function AttendancePage() {
  const [sessions, setSessions] = useState<SessionItem[]>([]);
  const [groups, setGroups] = useState<Group[]>([]);
  const [makeups, setMakeups] = useState<Makeup[]>([]);
  const [selected, setSelected] = useState<SessionItem | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const range = upcomingRange(21);
    const from = new Date(Date.now() - 14 * 24 * 60 * 60 * 1000).toISOString();
    Promise.all([
      api<Page<SessionItem>>(`/sessions?from=${encodeURIComponent(from)}&to=${encodeURIComponent(range.to)}&size=50`),
      api<Group[]>("/groups"),
      api<Makeup[]>("/makeup-entitlements"),
    ])
      .then(([agenda, groupList, makeupList]) => {
        setSessions(agenda.items);
        setGroups(groupList);
        setMakeups(makeupList);
      })
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  async function openSession(id: string) {
    try {
      setSelected(await api<SessionItem>(`/sessions/${id}`));
    } catch (err) {
      setError(errorMessage(err));
    }
  }

  const groupName = (id: string) => groups.find((group) => group.id === id)?.name || "Grupo";

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Asistencia</h1>
        <p className="mt-1 text-sm text-slate-500">Clases recientes y próximas, con recuperaciones abiertas.</p>
      </div>
      <PageState loading={loading} error={error} empty={!loading && sessions.length === 0} emptyText="No hay clases para revisar asistencia.">
        <div className="grid gap-4 lg:grid-cols-[1.2fr_0.8fr]">
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Clases</CardTitle>
            </CardHeader>
            <CardContent className="space-y-2">
              {sessions.map((session) => (
                <button
                  key={session.id}
                  type="button"
                  onClick={() => void openSession(session.id)}
                  className="flex w-full items-center justify-between rounded-xl bg-slate-50 px-3 py-2 text-left hover:bg-slate-100"
                >
                  <span>
                    <span className="block font-medium">{groupName(session.groupId)}</span>
                    <span className="text-sm text-slate-500">{formatDateTime(session.startsAt)}</span>
                  </span>
                  <Badge variant="secondary">{statusLabel(session.status)}</Badge>
                </button>
              ))}
            </CardContent>
          </Card>
          <div className="space-y-4">
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>Detalle</CardTitle>
              </CardHeader>
              <CardContent>
                {!selected ? (
                  <p className="text-sm text-slate-500">Elegí una clase para ver a los participantes.</p>
                ) : (
                  <ul className="space-y-2 text-sm">
                    {(selected.participants || []).map((person) => (
                      <li key={person.id} className="flex justify-between rounded-lg bg-slate-50 px-3 py-2">
                        <span>{person.studentName || "Alumno"}</span>
                        <span>{statusLabel(person.attendance)}</span>
                      </li>
                    ))}
                    {(selected.participants || []).length === 0 ? <li className="text-slate-500">Esta clase no tiene participantes.</li> : null}
                  </ul>
                )}
              </CardContent>
            </Card>
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>Recuperaciones</CardTitle>
              </CardHeader>
              <CardContent>
                {makeups.length === 0 ? (
                  <p className="text-sm text-slate-500">No hay derechos de recuperación.</p>
                ) : (
                  <ul className="space-y-2 text-sm">
                    {makeups.map((item) => (
                      <li key={item.id} className="flex justify-between rounded-lg bg-slate-50 px-3 py-2">
                        <span>{item.durationMinutes} min</span>
                        <span>{statusLabel(item.status)}</span>
                      </li>
                    ))}
                  </ul>
                )}
              </CardContent>
            </Card>
          </div>
        </div>
      </PageState>
      {selected ? (
        <Button variant="outline" onClick={() => setSelected(null)}>
          Cerrar detalle
        </Button>
      ) : null}
    </div>
  );
}
