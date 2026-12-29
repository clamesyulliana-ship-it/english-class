"use client";

import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, errorMessage } from "@/lib/api";
import { statusLabel } from "@/lib/format";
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
  const [group, setGroup] = useState<Group | null>(null);
  const [enrollments, setEnrollments] = useState<Enrollment[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.all([api<Group>(`/groups/${params.id}`), api<Enrollment[]>(`/groups/${params.id}/enrollments`)])
      .then(([data, list]) => {
        setGroup(data);
        setEnrollments(list);
      })
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, [params.id]);

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-semibold">{group?.name || "Grupo"}</h1>
      <PageState loading={loading} error={error} empty={!group} emptyText="No encontramos ese grupo.">
        {group ? (
          <div className="grid gap-4 lg:grid-cols-2">
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>Datos</CardTitle>
              </CardHeader>
              <CardContent className="space-y-2 text-sm text-slate-600">
                <p>Modalidad: {statusLabel(group.modality)}</p>
                <p>Cupo: {group.capacity}</p>
                <p>Zona horaria: {group.timezone}</p>
                <p>Aula: {group.meetingUrl || "Sin enlace"}</p>
                <p>Aviso: {group.sharedNotice || "—"}</p>
              </CardContent>
            </Card>
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>Matrículas</CardTitle>
              </CardHeader>
              <CardContent>
                {enrollments.length === 0 ? (
                  <p className="text-sm text-slate-500">Este grupo todavía no tiene alumnos matriculados.</p>
                ) : (
                  <ul className="space-y-2 text-sm">
                    {enrollments.map((item) => (
                      <li key={item.id} className="rounded-lg bg-slate-50 px-3 py-2">
                        Alumno {item.studentId.slice(0, 8)} · {statusLabel(item.status)} · desde {item.validFrom}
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
