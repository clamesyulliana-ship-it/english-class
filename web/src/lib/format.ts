const ZONE = "America/Montevideo";

export function formatDateTime(iso?: string | null): string {
  if (!iso) return "—";
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat("es-UY", {
    timeZone: ZONE,
    weekday: "short",
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(date);
}

export function formatDate(iso?: string | null): string {
  if (!iso) return "—";
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat("es-UY", {
    timeZone: ZONE,
    day: "2-digit",
    month: "short",
    year: "numeric",
  }).format(date);
}

export function formatTime(iso?: string | null): string {
  if (!iso) return "—";
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat("es-UY", {
    timeZone: ZONE,
    hour: "2-digit",
    minute: "2-digit",
  }).format(date);
}

export function greeting(name?: string | null): string {
  const hour = Number(
    new Intl.DateTimeFormat("en-US", { timeZone: ZONE, hour: "numeric", hour12: false }).format(new Date()),
  );
  const hello = hour < 12 ? "Buenos días" : hour < 19 ? "Buenas tardes" : "Buenas noches";
  return name ? `${hello}, ${name}` : hello;
}

export function statusLabel(status?: string | null): string {
  const labels: Record<string, string> = {
    SCHEDULED: "Programada",
    COMPLETED: "Cerrada",
    CANCELLED: "Cancelada",
    ACTIVE: "Activo",
    PAUSED: "Pausado",
    ENDED: "Finalizado",
    UNPAID: "Impaga",
    PARTIALLY_PAID: "Pago parcial",
    PAID: "Paga",
    VOID: "Anulada",
    OPEN: "Abierta",
    RESERVED: "Reservada",
    FULFILLED: "Usada",
    FORFEITED: "Perdida",
    INDIVIDUAL: "Individual",
    GROUP: "Grupal",
    EXPECTED: "Esperada",
    ATTENDED: "Asistió",
    NO_SHOW: "Falta",
    DRAFT: "Borrador",
    ISSUED: "Emitida",
  };
  return (status && labels[status]) || status || "—";
}

export function upcomingRange(days = 14): { from: string; to: string } {
  const from = new Date();
  const to = new Date(from.getTime() + days * 24 * 60 * 60 * 1000);
  return { from: from.toISOString(), to: to.toISOString() };
}

export function currentPeriod(): string {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: ZONE,
    year: "numeric",
    month: "2-digit",
  }).formatToParts(new Date());
  const year = parts.find((part) => part.type === "year")?.value;
  const month = parts.find((part) => part.type === "month")?.value;
  return `${year}-${month}`;
}
