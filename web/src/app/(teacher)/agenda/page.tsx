"use client";

import { FormEvent, useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";
import { formatDateTime, statusLabel } from "@/lib/format";
import { useI18n } from "@/lib/i18n";
import type { Group, Page, SessionItem } from "@/lib/types";

function toLocalInput(date: Date) {
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export default function AgendaPage() {
  const { t, locale } = useI18n();
  const now = new Date();
  const later = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000);
  const [from, setFrom] = useState(toLocalInput(now));
  const [to, setTo] = useState(toLocalInput(later));
  const [sessions, setSessions] = useState<SessionItem[]>([]);
  const [groups, setGroups] = useState<Group[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  async function load(event?: FormEvent) {
    event?.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const [agenda, groupList] = await Promise.all([
        api<Page<SessionItem>>(
          `/sessions?from=${encodeURIComponent(new Date(from).toISOString())}&to=${encodeURIComponent(new Date(to).toISOString())}&size=100`,
        ),
        api<Group[]>("/groups"),
      ]);
      setSessions(agenda.items);
      setGroups(groupList);
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const groupName = (id: string) => groups.find((group) => group.id === id)?.name || t("dash.group");

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">{t("agenda.title")}</h1>
        <p className="mt-1 text-sm text-slate-500">{t("agenda.subtitle")}</p>
      </div>
      <form className="grid gap-3 rounded-2xl bg-white p-4 shadow-sm sm:grid-cols-[1fr_1fr_auto]" onSubmit={load}>
        <div className="space-y-2">
          <Label htmlFor="from">{t("agenda.from")}</Label>
          <Input id="from" type="datetime-local" value={from} onChange={(e) => setFrom(e.target.value)} />
        </div>
        <div className="space-y-2">
          <Label htmlFor="to">{t("agenda.to")}</Label>
          <Input id="to" type="datetime-local" value={to} onChange={(e) => setTo(e.target.value)} />
        </div>
        <div className="flex items-end">
          <Button type="submit">{t("agenda.search")}</Button>
        </div>
      </form>
      <PageState loading={loading} error={error ? errorMessage(error, locale) : null} empty={!loading && sessions.length === 0} emptyText={t("agenda.empty")}>
        <ul className="space-y-3">
          {sessions.map((session) => (
            <li key={session.id} className="flex flex-col gap-2 rounded-2xl bg-white px-4 py-3 shadow-sm sm:flex-row sm:items-center sm:justify-between">
              <div>
                <p className="font-medium">{groupName(session.groupId)}</p>
                <p className="text-sm text-slate-500">{formatDateTime(session.startsAt, locale)}</p>
              </div>
              <Badge variant="secondary">{statusLabel(session.status, locale)}</Badge>
            </li>
          ))}
        </ul>
      </PageState>
    </div>
  );
}
