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
import { useI18n } from "@/lib/i18n";
import type { Page, Student } from "@/lib/types";
import { toast } from "sonner";

export default function StudentsPage() {
  const { t, locale } = useI18n();
  const [query, setQuery] = useState("");
  const [students, setStudents] = useState<Student[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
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
      setError(err);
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
      toast.success(t("students.created"));
      setOpen(false);
      setFullName("");
      setContactEmail("");
      setPhone("");
      await load();
    } catch (err) {
      toast.error(errorMessage(err, locale));
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-semibold">{t("students.title")}</h1>
          <p className="mt-1 text-sm text-slate-500">{t("students.subtitle")}</p>
        </div>
        <Button onClick={() => setOpen(true)}>{t("students.new")}</Button>
      </div>
      <form
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          void load();
        }}
      >
        <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder={t("students.search")} />
        <Button type="submit" variant="outline">
          {t("students.searchBtn")}
        </Button>
      </form>
      <PageState loading={loading} error={error ? errorMessage(error, locale) : null} empty={!loading && students.length === 0} emptyText={t("students.empty")}>
        <div className="overflow-hidden rounded-2xl bg-white shadow-sm">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>{t("students.name")}</TableHead>
                <TableHead>{t("students.email")}</TableHead>
                <TableHead>{t("students.portal")}</TableHead>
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
                  <TableCell>{student.userId ? t("students.invited") : t("students.noAccess")}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </div>
      </PageState>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{t("students.dialogTitle")}</DialogTitle>
            <DialogDescription>{t("students.dialogBody")}</DialogDescription>
          </DialogHeader>
          <form id="student-form" className="space-y-3" onSubmit={createStudent}>
            <div className="space-y-2">
              <Label htmlFor="fullName">{t("students.fullName")}</Label>
              <Input id="fullName" value={fullName} onChange={(e) => setFullName(e.target.value)} required />
            </div>
            <div className="space-y-2">
              <Label htmlFor="contactEmail">{t("students.contactEmail")}</Label>
              <Input id="contactEmail" type="email" value={contactEmail} onChange={(e) => setContactEmail(e.target.value)} />
            </div>
            <div className="space-y-2">
              <Label htmlFor="phone">{t("students.phone")}</Label>
              <Input id="phone" value={phone} onChange={(e) => setPhone(e.target.value)} />
            </div>
            <div className="space-y-2">
              <Label htmlFor="timezone">{t("auth.timezone")}</Label>
              <Input id="timezone" value={timezone} onChange={(e) => setTimezone(e.target.value)} required />
            </div>
          </form>
          <DialogFooter>
            <Button type="submit" form="student-form" disabled={saving}>
              {saving ? t("auth.saving") : t("students.create")}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
