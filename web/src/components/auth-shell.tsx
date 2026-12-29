"use client";

import { LanguageSwitch } from "@/components/language-switch";
import { useI18n } from "@/lib/i18n";

export function AuthShell({
  title,
  subtitle,
  children,
}: {
  title: string;
  subtitle: string;
  children: React.ReactNode;
}) {
  const { t } = useI18n();
  return (
    <div className="grid min-h-screen lg:grid-cols-[1.05fr_0.95fr]">
      <section className="relative hidden overflow-hidden bg-[#1a237e] px-12 py-16 text-white lg:flex lg:flex-col lg:justify-between">
        <div className="absolute -right-16 -top-16 h-64 w-64 rounded-full bg-white/10" />
        <div className="absolute -bottom-20 left-10 h-72 w-72 rounded-full bg-[#3949ab]/60" />
        <div className="relative">
          <p className="text-sm font-semibold tracking-[0.2em] text-blue-100">{t("brand.kicker")}</p>
          <h1 className="mt-6 max-w-md text-4xl font-semibold leading-tight">{t("brand.headline")}</h1>
          <p className="mt-4 max-w-md text-blue-100">{t("brand.blurb")}</p>
        </div>
        <p className="relative text-sm text-blue-100">{t("brand.zone")}</p>
      </section>
      <section className="flex items-center justify-center bg-[#f0f2f5] px-4 py-10">
        <div className="w-full max-w-md rounded-2xl bg-white p-8 shadow-xl shadow-slate-200">
          <div className="flex items-center justify-between gap-3">
            <p className="text-sm font-semibold text-[#1a237e] lg:hidden">English Class</p>
            <div className="ml-auto">
              <LanguageSwitch />
            </div>
          </div>
          <h2 className="mt-2 text-2xl font-semibold text-slate-800">{title}</h2>
          <p className="mt-2 text-sm text-slate-500">{subtitle}</p>
          <div className="mt-6">{children}</div>
        </div>
      </section>
    </div>
  );
}
