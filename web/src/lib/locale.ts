import type { Locale } from "@/lib/messages";

export const LOCALE_STORAGE_KEY = "ec_lang";

export function currentLocale(): Locale {
  if (typeof window === "undefined") return "en";
  const saved = window.localStorage.getItem(LOCALE_STORAGE_KEY);
  return saved === "es" || saved === "en" ? saved : "en";
}
