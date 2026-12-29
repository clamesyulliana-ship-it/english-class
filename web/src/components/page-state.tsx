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
  if (loading) {
    return <div className="rounded-2xl bg-white p-8 text-sm text-slate-500 shadow-sm">Cargando datos…</div>;
  }
  if (error) {
    return <div className="rounded-2xl border border-red-100 bg-red-50 p-8 text-sm text-red-700">{error}</div>;
  }
  if (empty) {
    return <div className="rounded-2xl bg-white p-8 text-sm text-slate-500 shadow-sm">{emptyText || "Todavía no hay datos para mostrar."}</div>;
  }
  return <>{children}</>;
}
