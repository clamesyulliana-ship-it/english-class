"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import {
  BookOpen,
  CalendarDays,
  ClipboardCheck,
  CreditCard,
  FileBarChart,
  GraduationCap,
  LayoutDashboard,
  LogOut,
  Menu,
  UserRound,
  Users,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { isTeacher, useAuth } from "@/components/auth-provider";

const NAV = [
  { href: "/inicio", label: "Inicio", icon: LayoutDashboard },
  { href: "/calendario", label: "Calendario", icon: CalendarDays },
  { href: "/alumnos", label: "Alumnos", icon: GraduationCap },
  { href: "/grupos", label: "Grupos", icon: Users },
  { href: "/agenda", label: "Agenda", icon: BookOpen },
  { href: "/asistencia", label: "Asistencia", icon: ClipboardCheck },
  { href: "/cobros", label: "Cobros", icon: CreditCard },
  { href: "/informes", label: "Informes", icon: FileBarChart },
  { href: "/perfil", label: "Perfil", icon: UserRound },
];

function NavLinks({ onNavigate }: { onNavigate?: () => void }) {
  const pathname = usePathname();
  return (
    <nav className="flex flex-col gap-1 px-3">
      {NAV.map((item) => {
        const active = pathname === item.href || pathname.startsWith(`${item.href}/`);
        const Icon = item.icon;
        return (
          <Link
            key={item.href}
            href={item.href}
            onClick={onNavigate}
            className={`flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition ${
              active ? "bg-white text-[#1a237e] shadow-sm" : "text-blue-50 hover:bg-white/10"
            }`}
          >
            <Icon className="size-4" />
            {item.label}
          </Link>
        );
      })}
    </nav>
  );
}

export function TeacherShell({ children }: { children: React.ReactNode }) {
  const { me, loading, logout } = useAuth();
  const router = useRouter();
  const [open, setOpen] = useState(false);

  useEffect(() => {
    if (loading) return;
    if (!me) router.replace("/login");
    else if (!isTeacher(me)) router.replace("/portal");
  }, [loading, me, router]);

  if (loading || !me || !isTeacher(me)) {
    return <div className="flex min-h-screen items-center justify-center bg-[#f0f2f5] text-slate-500">Cargando el aula…</div>;
  }

  async function onLogout() {
    await logout();
    router.replace("/login");
  }

  return (
    <div className="min-h-screen bg-[#f0f2f5]">
      <aside className="fixed inset-y-0 left-0 hidden w-64 flex-col bg-[#1a237e] py-6 text-white lg:flex">
        <div className="px-6 pb-6">
          <p className="text-xs font-semibold tracking-[0.18em] text-blue-200">ENGLISH CLASS</p>
          <p className="mt-2 text-lg font-semibold">Panel docente</p>
        </div>
        <NavLinks />
        <div className="mt-auto px-4">
          <Button variant="ghost" className="w-full justify-start text-blue-50 hover:bg-white/10 hover:text-white" onClick={onLogout}>
            <LogOut className="size-4" />
            Cerrar sesión
          </Button>
        </div>
      </aside>
      <div className="lg:pl-64">
        <header className="sticky top-0 z-20 flex items-center justify-between border-b border-slate-200 bg-white/90 px-4 py-3 backdrop-blur lg:px-8">
          <div className="flex items-center gap-3">
            <Button variant="outline" size="icon" className="lg:hidden" onClick={() => setOpen(true)} aria-label="Abrir menú">
              <Menu className="size-4" />
            </Button>
            <div>
              <p className="text-sm font-medium text-slate-800">{me.displayName}</p>
              <p className="text-xs text-slate-500">{me.email}</p>
            </div>
          </div>
          <Button variant="outline" className="lg:hidden" onClick={onLogout}>
            Salir
          </Button>
        </header>
        <main className="px-4 py-6 lg:px-8">{children}</main>
      </div>
      <Sheet open={open} onOpenChange={setOpen}>
        <SheetContent side="left" className="w-72 bg-[#1a237e] p-0 text-white">
          <SheetHeader className="px-6 py-6 text-left">
            <SheetTitle className="text-white">English Class</SheetTitle>
          </SheetHeader>
          <NavLinks onNavigate={() => setOpen(false)} />
        </SheetContent>
      </Sheet>
    </div>
  );
}
