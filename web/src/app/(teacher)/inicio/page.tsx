"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useAuth } from "@/components/auth-provider";
import { PageState } from "@/components/page-state";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, errorMessage } from "@/lib/api";
import { formatDate, formatTime, greeting, statusLabel, upcomingRange } from "@/lib/format";
import { useI18n } from "@/lib/i18n";
import type { Group, Page, SessionItem, Student } from "@/lib/types";

export default function DashboardPage() {
  const { me } = useAuth();
  const { t, locale } = useI18n();
  const [sessions, setSessions] = useState<SessionItem[]>([]);
  const [groups, setGroups] = useState<Group[]>([]);
  const [students, setStudents] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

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
      .catch((err) => setError(err))
      .finally(() => setLoading(false));
  }, []);

  const groupName = (id: string) => groups.find((group) => group.id === id)?.name || t("dash.group");

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-slate-800">{greeting(me?.displayName, locale)}</h1>
        <p className="mt-1 text-sm text-slate-500">{t("dash.subtitle")}</p>
      </div>
      <div className="grid gap-4 md:grid-cols-3">
        <Card className="shadow-sm">
          <CardHeader>
            <CardTitle className="text-sm text-slate-500">{t("dash.upcoming")}</CardTitle>
          </CardHeader>
          <CardContent className="text-3xl font-semibold">{loading ? "…" : sessions.length}</CardContent>
        </Card>
        <Card className="shadow-sm">
          <CardHeader>
            <CardTitle className="text-sm text-slate-500">{t("dash.students")}</CardTitle>
          </CardHeader>
          <CardContent className="text-3xl font-semibold">{loading ? "…" : students}</CardContent>
        </Card>
        <Card className="shadow-sm">
          <CardHeader>
            <CardTitle className="text-sm text-slate-500">{t("dash.groups")}</CardTitle>
          </CardHeader>
          <CardContent className="text-3xl font-semibold">{loading ? "…" : groups.length}</CardContent>
        </Card>
      </div>
      <Card className="shadow-sm">
        <CardHeader className="flex flex-row items-center justify-between">
          <CardTitle>{t("dash.agenda")}</CardTitle>
          <Link href="/calendario" className="text-sm text-[#1a237e] hover:underline">
            {t("dash.seeCalendar")}
          </Link>
        </CardHeader>
        <CardContent>
          <PageState loading={loading} error={error ? errorMessage(error, locale) : null} empty={!loading && sessions.length === 0} emptyText={t("dash.empty")}>
            <ul className="divide-y divide-slate-100">
              {sessions.map((session) => (
                <li key={session.id} className="flex flex-col gap-1 py-3 sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <p className="font-medium text-slate-800">{groupName(session.groupId)}</p>
                    <p className="text-sm text-slate-500">
                      {formatDate(session.startsAt, locale)} · {formatTime(session.startsAt, locale)}–{formatTime(session.endsAt, locale)}
                    </p>
                  </div>
                  <Badge variant="secondary">{statusLabel(session.status, locale)}</Badge>
                </li>
              ))}
            </ul>
          </PageState>
        </CardContent>
      </Card>
    </div>
  );
}
