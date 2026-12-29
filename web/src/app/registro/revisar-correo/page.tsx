"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { FormEvent, Suspense, useState } from "react";
import { AuthShell } from "@/components/auth-shell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";

function CheckEmailForm() {
  const params = useSearchParams();
  const [email, setEmail] = useState(params.get("email") || "");
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);

  async function resend(event: FormEvent) {
    event.preventDefault();
    setPending(true);
    setError(null);
    try {
      const result = await api<{ detail: string }>("/auth/resend-confirmation", {
        method: "POST",
        auth: false,
        body: { email },
      });
      setMessage(result.detail || "Si la cuenta está pendiente, enviaremos otro correo.");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setPending(false);
    }
  }

  return (
    <AuthShell title="Revisá tu correo" subtitle="Te enviamos un enlace para confirmar la cuenta. Hasta entonces no vas a poder iniciar sesión.">
      <p className="text-sm text-slate-600">
        Cuando abras el enlace, vas a llegar a la página de confirmación. Si no lo ves, revisá spam o pedí otro correo.
      </p>
      <form className="mt-6 space-y-4" onSubmit={resend}>
        <div className="space-y-2">
          <Label htmlFor="email">Correo de la cuenta</Label>
          <Input id="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </div>
        {message ? <p className="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700">{message}</p> : null}
        {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p> : null}
        <Button type="submit" className="h-10 w-full" disabled={pending}>
          {pending ? "Enviando…" : "Reenviar confirmación"}
        </Button>
      </form>
      <p className="mt-4 text-sm">
        <Link href="/confirmar-correo" className="text-[#1a237e] hover:underline">
          Ya tengo el código del correo
        </Link>
      </p>
    </AuthShell>
  );
}

export default function CheckEmailPage() {
  return (
    <Suspense fallback={<div className="p-8 text-sm text-slate-500">Cargando…</div>}>
      <CheckEmailForm />
    </Suspense>
  );
}
