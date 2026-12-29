"use client";

import { useI18n } from "@/lib/i18n";
import type { Locale } from "@/lib/messages";

export function LanguageSwitch({ tone = "light" }: { tone?: "light" | "dark" }) {
  const { locale, setLocale, t } = useI18n();
  const base = tone === "dark" ? "border-white/30 text-white" : "border-slate-200 text-slate-700";
  const active = tone === "dark" ? "bg-white text-[#1a237e]" : "bg-[#1a237e] text-white";

  return (
    <div className={`inline-flex rounded-full border p-0.5 text-xs font-medium ${base}`} role="group" aria-label={t("lang.switch")}>
      {(["en", "es"] as Locale[]).map((item) => (
        <button
          key={item}
          type="button"
          onClick={() => setLocale(item)}
          className={`rounded-full px-2.5 py-1 ${locale === item ? active : ""}`}
        >
          {t(`lang.${item}`)}
        </button>
      ))}
    </div>
  );
}
