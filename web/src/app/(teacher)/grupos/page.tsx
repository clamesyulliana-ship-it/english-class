"use client";

import Link from "next/link";
import { FormEvent, useEffect, useState } from "react";
import { PageState } from "@/components/page-state";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";
import { statusLabel } from "@/lib/format";
import type { Group } from "@/lib/types";
import { toast } from "sonner";

export default function GroupsPage() {
  const [groups, setGroups] = useState<Group[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [open, setOpen] = useState(false);
  const [name, setName] = useState("");
  const [modality, setModality] = useState("GROUP");
  const [capacity, setCapacity] = useState("4");
  const [timezone, setTimezone] = useState("America/Montevideo");
  const [meetingUrl, setMeetingUrl] = useState("");
  const [saving, setSaving] = useState(false);

  async function load() {
    setLoading(true);
    try {
      setGroups(await api<Group[]>("/groups"));
      setError(null);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function createGroup(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    try {
      await api("/groups", {
        method: "POST",
        body: {
          name,
          modality,
          capacity: modality === "INDIVIDUAL" ? 1 : Number(capacity),
          timezone,
          meetingUrl: meetingUrl || null,
        },
      });
      toast.success("Grupo creado.");
      setOpen(false);
      setName("");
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
          <h1 className="text-2xl font-semibold">Grupos</h1>
          <p className="mt-1 text-sm text-slate-500">Un individual admite un alumno. Un grupo comparte la clase.</p>
        </div>
        <Button onClick={() => setOpen(true)}>Nuevo grupo</Button>
      </div>
      <PageState loading={loading} error={error} empty={!loading && groups.length === 0} emptyText="Todavía no hay grupos.">
        <div className="grid gap-4 md:grid-cols-2">
          {groups.map((group) => (
            <Card key={group.id} className="shadow-sm">
              <CardHeader className="flex flex-row items-start justify-between">
                <CardTitle>
                  <Link href={`/grupos/${group.id}`} className="hover:underline">
                    {group.name}
                  </Link>
                </CardTitle>
                <Badge variant="secondary">{statusLabel(group.modality)}</Badge>
              </CardHeader>
              <CardContent className="text-sm text-slate-500">
                Cupo {group.capacity} · {group.timezone}
              </CardContent>
            </Card>
          ))}
        </div>
      </PageState>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Nuevo grupo</DialogTitle>
            <DialogDescription>El enlace del aula, si lo cargás, tiene que ser https.</DialogDescription>
          </DialogHeader>
          <form id="group-form" className="space-y-3" onSubmit={createGroup}>
            <div className="space-y-2">
              <Label htmlFor="group-name">Nombre</Label>
              <Input id="group-name" value={name} onChange={(e) => setName(e.target.value)} required />
            </div>
            <div className="space-y-2">
              <Label htmlFor="modality">Modalidad</Label>
              <select
                id="modality"
                className="h-8 w-full rounded-lg border border-input bg-transparent px-2.5 text-sm"
                value={modality}
                onChange={(e) => setModality(e.target.value)}
              >
                <option value="GROUP">Grupal</option>
                <option value="INDIVIDUAL">Individual</option>
              </select>
            </div>
            {modality === "GROUP" ? (
              <div className="space-y-2">
                <Label htmlFor="capacity">Cupo</Label>
                <Input id="capacity" type="number" min={2} value={capacity} onChange={(e) => setCapacity(e.target.value)} required />
              </div>
            ) : null}
            <div className="space-y-2">
              <Label htmlFor="group-tz">Zona horaria</Label>
              <Input id="group-tz" value={timezone} onChange={(e) => setTimezone(e.target.value)} required />
            </div>
            <div className="space-y-2">
              <Label htmlFor="meeting">Enlace del aula</Label>
              <Input id="meeting" value={meetingUrl} onChange={(e) => setMeetingUrl(e.target.value)} placeholder="https://" />
            </div>
          </form>
          <DialogFooter>
            <Button type="submit" form="group-form" disabled={saving}>
              {saving ? "Guardando…" : "Crear grupo"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
