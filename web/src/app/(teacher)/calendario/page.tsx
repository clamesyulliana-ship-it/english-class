"use client";

import { useEffect, useMemo, useState } from "react";
import { PageState } from "@/components/page-state";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, errorMessage } from "@/lib/api";
import { formatDate, formatTime, statusLabel } from "@/lib/format";
import type { Group, Page, SessionItem } from "@/lib/types";

export default function CalendarPage() {
  const [sessions, setSessions] = useState<SessionItem[]>([]);
  const [groups, setGroups] = useState<Group[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const from = new Date();
    from.setDate(1);
    from.setHours(0, 0, 0, 0);
    const to = new Date(from);
    to.setMonth(to.getMonth() + 2);
    Promise.all([
      api<Page<SessionItem>>(`/sessions?from=${encodeURIComponent(from.toISOString())}&to=${encodeURIComponent(to.toISOString())}&size=100`),
      api<Group[]>("/groups"),
    ])
      .then(([agenda, groupList]) => {
        setSessions(agenda.items);
        setGroups(groupList);
      })
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  const grouped = useMemo(() => {
    const map = new Map<string, SessionItem[]>();
    for (const session of sessions) {
      const key = formatDate(session.startsAt);
      map.set(key, [...(map.get(key) || []), session]);
    }
    return [...map.entries()];
  }, [sessions]);

  const groupName = (id: string) => groups.find((group) => group.id === id)?.name || "Grupo";

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Calendario</h1>
        <p className="mt-1 text-sm text-slate-500">Clases del mes actual y el siguiente, en America/Montevideo.</p>
      </div>
      <PageState loading={loading} error={error} empty={!loading && sessions.length === 0} emptyText="No hay clases en este período.">
        <div className="space-y-4">
          {grouped.map(([day, items]) => (
            <Card key={day} className="shadow-sm">
              <CardHeader>
                <CardTitle className="text-base">{day}</CardTitle>
              </CardHeader>
              <CardContent className="space-y-3">
                {items.map((session) => (
                  <div key={session.id} className="flex flex-col gap-1 rounded-xl bg-slate-50 px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
                    <div>
                      <p className="font-medium">{groupName(session.groupId)}</p>
                      <p className="text-sm text-slate-500">
                        {formatTime(session.startsAt)}–{formatTime(session.endsAt)}
                      </p>
                    </div>
                    <Badge variant="secondary">{statusLabel(session.status)}</Badge>
                  </div>
                ))}
              </CardContent>
            </Card>
          ))}
        </div>
      </PageState>
    </div>
  );
}
