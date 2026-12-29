"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { FormEvent, useState } from "react";
import { AuthShell } from "@/components/auth-shell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";

export default function RegisterPage() {
  const router = useRouter();
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [timezone, setTimezone] = useState("America/Montevideo");
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (password.length < 12) {
      setError("La contraseña debe tener al menos 12 caracteres.");
      return;
    }
    setPending(true);
    setError(null);
    try {
      await api("/auth/register", {
        method: "POST",
        auth: false,
        body: { email, password, displayName, timezone: timezone || undefined },
      });
      router.push(`/registro/revisar-correo?email=${encodeURIComponent(email)}`);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setPending(false);
    }
  }

  return (
    <AuthShell title="Crear cuenta docente" subtitle="El alta pública crea una profesora. El rol no se elige y la cuenta queda pendiente hasta confirmar el correo.">
      <form className="space-y-4" onSubmit={onSubmit}>
        <div className="space-y-2">
          <Label htmlFor="name">Nombre</Label>
          <Input id="name" value={displayName} onChange={(e) => setDisplayName(e.target.value)} required />
        </div>
        <div className="space-y-2">
          <Label htmlFor="email">Correo</Label>
          <Input id="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </div>
        <div className="space-y-2">
          <Label htmlFor="password">Contraseña</Label>
          <Input id="password" type="password" value={password} onChange={(e) => setPassword(e.target.value)} minLength={12} required />
          <p className="text-xs text-slate-500">Mínimo 12 caracteres.</p>
        </div>
        <div className="space-y-2">
          <Label htmlFor="timezone">Zona horaria</Label>
          <Input id="timezone" value={timezone} onChange={(e) => setTimezone(e.target.value)} placeholder="America/Montevideo" />
          <p className="text-xs text-slate-500">Opcional. Si la dejás vacía, se usa America/Montevideo.</p>
        </div>
        {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p> : null}
        <Button type="submit" className="h-10 w-full" disabled={pending}>
          {pending ? "Creando cuenta…" : "Registrarme"}
        </Button>
      </form>
      <p className="mt-4 text-sm text-slate-600">
        ¿Ya tenés cuenta?{" "}
        <Link href="/login" className="font-medium text-[#1a237e] hover:underline">
          Iniciar sesión
        </Link>
      </p>
    </AuthShell>
  );
}
