import { Locale, translate } from "@/lib/messages";

const ZONE = "America/Montevideo";

function tag(locale: Locale) {
  return locale === "es" ? "es-UY" : "en-US";
}

export function formatDateTime(iso?: string | null, locale: Locale = "en"): string {
  if (!iso) return "—";
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat(tag(locale), {
    timeZone: ZONE,
    weekday: "short",
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(date);
}

export function formatDate(iso?: string | null, locale: Locale = "en"): string {
  if (!iso) return "—";
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat(tag(locale), {
    timeZone: ZONE,
    day: "2-digit",
    month: "short",
    year: "numeric",
  }).format(date);
}

export function formatTime(iso?: string | null, locale: Locale = "en"): string {
  if (!iso) return "—";
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat(tag(locale), {
    timeZone: ZONE,
    hour: "2-digit",
    minute: "2-digit",
  }).format(date);
}

export function greeting(name?: string | null, locale: Locale = "en"): string {
  const hour = Number(
    new Intl.DateTimeFormat("en-US", { timeZone: ZONE, hour: "numeric", hour12: false }).format(new Date()),
  );
  const hello = hour < 12 ? translate(locale, "greet.morning") : hour < 19 ? translate(locale, "greet.afternoon") : translate(locale, "greet.evening");
  return name ? `${hello}, ${name}` : hello;
}

export function statusLabel(status?: string | null, locale: Locale = "en"): string {
  if (!status) return "—";
  const key = `status.${status}`;
  const text = translate(locale, key);
  return text === key ? status : text;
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
