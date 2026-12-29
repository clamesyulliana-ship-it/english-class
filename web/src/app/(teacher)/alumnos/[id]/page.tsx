"use client";

import { useParams } from "next/navigation";
import { FormEvent, useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";
import type { Student } from "@/lib/types";
import { toast } from "sonner";

export default function StudentDetailPage() {
  const params = useParams<{ id: string }>();
  const [student, setStudent] = useState<Student | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [email, setEmail] = useState("");
  const [inviting, setInviting] = useState(false);

  useEffect(() => {
    api<Student>(`/students/${params.id}`)
      .then((data) => {
        setStudent(data);
        setEmail(data.contactEmail || "");
      })
      .catch((err) => setError(errorMessage(err)))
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
      toast.success("Invitación enviada al portal.");
      const data = await api<Student>(`/students/${params.id}`);
      setStudent(data);
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setInviting(false);
    }
  }

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-semibold">Ficha del alumno</h1>
      <PageState loading={loading} error={error} empty={!student} emptyText="No encontramos esa ficha.">
        {student ? (
          <div className="grid gap-4 lg:grid-cols-2">
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>{student.fullName}</CardTitle>
              </CardHeader>
              <CardContent className="space-y-2 text-sm text-slate-600">
                <p>Correo: {student.contactEmail || "—"}</p>
                <p>Teléfono: {student.phone || "—"}</p>
                <p>Zona horaria: {student.timezone}</p>
                <p>Estado: {student.active ? "Activo" : "Inactivo"}</p>
                <p>Portal: {student.userId ? "Ya tiene cuenta vinculada" : "Todavía no tiene acceso"}</p>
              </CardContent>
            </Card>
            <Card className="shadow-sm">
              <CardHeader>
                <CardTitle>Invitar al portal</CardTitle>
              </CardHeader>
              <CardContent>
                {student.userId ? (
                  <p className="text-sm text-slate-500">Esta ficha ya está vinculada a una cuenta.</p>
                ) : (
                  <form className="space-y-3" onSubmit={invite}>
                    <div className="space-y-2">
                      <Label htmlFor="invite-email">Correo de la invitación</Label>
                      <Input id="invite-email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
                      <p className="text-xs text-slate-500">Si lo dejás vacío, se usa el correo de contacto de la ficha.</p>
                    </div>
                    <Button type="submit" disabled={inviting}>
                      {inviting ? "Enviando…" : "Enviar invitación"}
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
