"use client";

import Link from "next/link";
import { FormEvent, useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { api, errorMessage } from "@/lib/api";
import type { Page, Student } from "@/lib/types";
import { toast } from "sonner";

export default function StudentsPage() {
  const [query, setQuery] = useState("");
  const [students, setStudents] = useState<Student[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [open, setOpen] = useState(false);
  const [fullName, setFullName] = useState("");
  const [contactEmail, setContactEmail] = useState("");
  const [phone, setPhone] = useState("");
  const [timezone, setTimezone] = useState("America/Montevideo");
  const [saving, setSaving] = useState(false);

  async function load(q = query) {
    setLoading(true);
    setError(null);
    try {
      const page = await api<Page<Student>>(`/students?q=${encodeURIComponent(q)}&size=50&sort=fullName`);
      setStudents(page.items);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load("");
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function createStudent(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    try {
      await api("/students", {
        method: "POST",
        body: {
          fullName,
          contactEmail: contactEmail || null,
          phone: phone || null,
          timezone,
        },
      });
      toast.success("Ficha creada. El acceso al portal se invita después.");
      setOpen(false);
      setFullName("");
      setContactEmail("");
      setPhone("");
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-semibold">Alumnos</h1>
          <p className="mt-1 text-sm text-slate-500">La ficha no crea el inicio de sesión. Eso se hace con la invitación.</p>
        </div>
        <Button onClick={() => setOpen(true)}>Nuevo alumno</Button>
      </div>
      <form
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          void load();
        }}
      >
        <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Buscar por nombre o correo" />
        <Button type="submit" variant="outline">
          Buscar
        </Button>
      </form>
      <PageState loading={loading} error={error} empty={!loading && students.length === 0} emptyText="Todavía no hay alumnos. Creá la primera ficha.">
        <div className="overflow-hidden rounded-2xl bg-white shadow-sm">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Nombre</TableHead>
                <TableHead>Correo</TableHead>
                <TableHead>Portal</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {students.map((student) => (
                <TableRow key={student.id}>
                  <TableCell>
                    <Link href={`/alumnos/${student.id}`} className="font-medium text-[#1a237e] hover:underline">
                      {student.fullName}
                    </Link>
                  </TableCell>
                  <TableCell>{student.contactEmail || "—"}</TableCell>
                  <TableCell>{student.userId ? "Invitado" : "Sin acceso"}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </div>
      </PageState>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Nueva ficha de alumno</DialogTitle>
            <DialogDescription>Esto guarda los datos del alumno. No crea su usuario.</DialogDescription>
          </DialogHeader>
          <form id="student-form" className="space-y-3" onSubmit={createStudent}>
            <div className="space-y-2">
              <Label htmlFor="fullName">Nombre completo</Label>
              <Input id="fullName" value={fullName} onChange={(e) => setFullName(e.target.value)} required />
            </div>
            <div className="space-y-2">
              <Label htmlFor="contactEmail">Correo de contacto</Label>
              <Input id="contactEmail" type="email" value={contactEmail} onChange={(e) => setContactEmail(e.target.value)} />
            </div>
            <div className="space-y-2">
              <Label htmlFor="phone">Teléfono</Label>
              <Input id="phone" value={phone} onChange={(e) => setPhone(e.target.value)} />
            </div>
            <div className="space-y-2">
              <Label htmlFor="timezone">Zona horaria</Label>
              <Input id="timezone" value={timezone} onChange={(e) => setTimezone(e.target.value)} required />
            </div>
          </form>
          <DialogFooter>
            <Button type="submit" form="student-form" disabled={saving}>
              {saving ? "Guardando…" : "Crear ficha"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
