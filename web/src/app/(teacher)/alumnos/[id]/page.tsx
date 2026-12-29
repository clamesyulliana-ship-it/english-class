"use client";

import { useParams } from "next/navigation";
import { FormEvent, useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";
import { useI18n } from "@/lib/i18n";
import type { Student } from "@/lib/types";
import { toast } from "sonner";

export default function StudentDetailPage() {
  const params = useParams<{ id: string }>();
  const { t, locale } = useI18n();
  const [student, setStudent] = useState<Student | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [email, setEmail] = useState("");
  const [inviting, setInviting] = useState(false);

  useEffect(() => {
    api<Student>(`/students/${params.id}`)
      .then((data) => {
        setStudent(data);
        setEmail(data.contactEmail || "");
      })
      .catch((err) => setError(err))
      .finally(() => setLoading(false));
  }, [params.id]);

  async function invite(event: FormEvent) {
    event.preventDefault();
    setInviting(true);
    try {
      await api(`/students/${params.id}/invite`, {
        method: "POST",
        body: email ? { email } : {},
      });
      toast.success(t("student.invited"));
      const data = await api<Student>(`/students/${params.id}`);
      setStudent(data);
    } catch (err) {
      toast.error(errorMessage(err, locale));
    } finally {
      setInviting(false);
    }
  }

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-semibold">{t("student.title")}</h1>
      <PageState loading={loading} error={error ? errorMessage(error, locale) : null} empty={!student} emptyText={t("student.missing")}>
        {student ? (
          <div className="grid gap-4 lg:grid-cols-2">
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>{student.fullName}</CardTitle>
              </CardHeader>
              <CardContent className="space-y-2 text-sm text-slate-600">
                <p>{t("student.email")}: {student.contactEmail || "—"}</p>
                <p>{t("student.phone")}: {student.phone || "—"}</p>
                <p>{t("student.timezone")}: {student.timezone}</p>
                <p>{t("student.status")}: {student.active ? t("student.active") : t("student.inactive")}</p>
                <p>{t("student.portal")}: {student.userId ? t("student.linked") : t("student.unlinked")}</p>
              </CardContent>
            </Card>
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>{t("student.inviteTitle")}</CardTitle>
              </CardHeader>
              <CardContent>
                {student.userId ? (
                  <p className="text-sm text-slate-500">{t("student.alreadyLinked")}</p>
                ) : (
                  <form className="space-y-3" onSubmit={invite}>
                    <div className="space-y-2">
                      <Label htmlFor="invite-email">{t("student.inviteEmail")}</Label>
                      <Input id="invite-email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
                      <p className="text-xs text-slate-500">{t("student.inviteHint")}</p>
                    </div>
                    <Button type="submit" disabled={inviting}>
                      {inviting ? t("auth.sending") : t("student.sendInvite")}
                    </Button>
                  </form>
                )}
              </CardContent>
            </Card>
          </div>
        ) : null}
      </PageState>
    </div>
  );
}
