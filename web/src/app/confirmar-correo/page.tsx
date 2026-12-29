"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { FormEvent, Suspense, useEffect, useRef, useState } from "react";
import { AuthShell } from "@/components/auth-shell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";

function ConfirmEmailForm() {
  const params = useSearchParams();
  const initial = params.get("token") || "";
  const [token, setToken] = useState(initial);
  const [status, setStatus] = useState<"idle" | "ok" | "error">(initial ? "idle" : "idle");
  const [message, setMessage] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const started = useRef(false);

  async function confirm(value: string) {
    setPending(true);
    setMessage(null);
    try {
      await api("/auth/confirm-email", { method: "POST", auth: false, body: { token: value } });
      setStatus("ok");
      setMessage("Correo confirmado. Ya podés iniciar sesión.");
    } catch (err) {
      setStatus("error");
      setMessage(errorMessage(err) || "El enlace no sirve. Pedí otro correo de confirmación.");
    } finally {
      setPending(false);
    }
  }

  useEffect(() => {
    if (initial && !started.current) {
      started.current = true;
      void confirm(initial);
    }
    // Confirm once when the email link includes the token.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [initial]);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    await confirm(token);
  }

  return (
    <AuthShell title="Confirmar correo" subtitle="Esta página activa la cuenta docente con el token del mensaje.">
      {status === "ok" ? (
        <div className="space-y-4">
          <p className="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700">{message}</p>
          <Link href="/login" className="inline-flex h-10 w-full items-center justify-center rounded-lg bg-primary text-sm font-medium text-primary-foreground">
            Ir a iniciar sesión
          </Link>
        </div>
      ) : (
        <form className="space-y-4" onSubmit={onSubmit}>
          <div className="space-y-2">
            <Label htmlFor="token">Token de confirmación</Label>
            <Input id="token" value={token} onChange={(e) => setToken(e.target.value)} required />
          </div>
          {message ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{message}</p> : null}
          <Button type="submit" className="h-10 w-full" disabled={pending}>
            {pending ? "Confirmando…" : "Confirmar correo"}
          </Button>
          <Link href="/registro/revisar-correo" className="block text-center text-sm text-[#1a237e] hover:underline">
            Reenviar el correo
          </Link>
        </form>
      )}
    </AuthShell>
  );
}

export default function ConfirmEmailPage() {
  return (
    <Suspense fallback={<div className="p-8 text-sm text-slate-500">Cargando…</div>}>
      <ConfirmEmailForm />
    </Suspense>
  );
}
