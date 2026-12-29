"use client";

import { useI18n } from "@/lib/i18n";

export function PageState({
  loading,
  error,
  empty,
  emptyText,
  children,
}: {
  loading: boolean;
  error: string | null;
  empty?: boolean;
  emptyText?: string;
  children: React.ReactNode;
}) {
  const { t } = useI18n();
  if (loading) {
    return <div className="rounded-2xl bg-white p-8 text-sm text-slate-500 shadow-sm">{t("state.loadingData")}</div>;
  }
  if (error) {
    return <div className="rounded-2xl border border-red-100 bg-red-50 p-8 text-sm text-red-700">{error}</div>;
  }
  if (empty) {
    return <div className="rounded-2xl bg-white p-8 text-sm text-slate-500 shadow-sm">{emptyText || t("state.empty")}</div>;
  }
  return <>{children}</>;
}
