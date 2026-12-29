"use client";

import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, errorMessage } from "@/lib/api";
import { statusLabel } from "@/lib/format";
import { useI18n } from "@/lib/i18n";
import type { Group } from "@/lib/types";

type Enrollment = {
  id: string;
  studentId: string;
  status: string;
  validFrom: string;
  validTo?: string | null;
};

export default function GroupDetailPage() {
  const params = useParams<{ id: string }>();
  const { t, locale } = useI18n();
  const [group, setGroup] = useState<Group | null>(null);
  const [enrollments, setEnrollments] = useState<Enrollment[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  useEffect(() => {
    Promise.all([api<Group>(`/groups/${params.id}`), api<Enrollment[]>(`/groups/${params.id}/enrollments`)])
      .then(([data, list]) => {
        setGroup(data);
        setEnrollments(list);
      })
      .catch((err) => setError(err))
      .finally(() => setLoading(false));
  }, [params.id]);

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-semibold">{group?.name || t("group.fallback")}</h1>
      <PageState loading={loading} error={error ? errorMessage(error, locale) : null} empty={!group} emptyText={t("group.missing")}>
        {group ? (
          <div className="grid gap-4 lg:grid-cols-2">
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>{t("group.data")}</CardTitle>
              </CardHeader>
              <CardContent className="space-y-2 text-sm text-slate-600">
                <p>{t("group.modality")}: {statusLabel(group.modality, locale)}</p>
                <p>{t("group.capacity")}: {group.capacity}</p>
                <p>{t("group.timezone")}: {group.timezone}</p>
                <p>{t("group.meeting")}: {group.meetingUrl || t("group.noLink")}</p>
                <p>{t("group.notice")}: {group.sharedNotice || "—"}</p>
              </CardContent>
            </Card>
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>{t("group.enrollments")}</CardTitle>
              </CardHeader>
              <CardContent>
                {enrollments.length === 0 ? (
                  <p className="text-sm text-slate-500">{t("group.noEnrollments")}</p>
                ) : (
                  <ul className="space-y-2 text-sm">
                    {enrollments.map((item) => (
                      <li key={item.id} className="rounded-lg bg-slate-50 px-3 py-2">
                        {t("group.student")} {item.studentId.slice(0, 8)} · {statusLabel(item.status, locale)} · {t("group.from")} {item.validFrom}
                      </li>
                    ))}
                  </ul>
                )}
              </CardContent>
            </Card>
          </div>
        ) : null}
      </PageState>
    </div>
  );
}
