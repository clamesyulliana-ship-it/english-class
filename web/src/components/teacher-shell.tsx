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
import { LanguageSwitch } from "@/components/language-switch";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { isTeacher, useAuth } from "@/components/auth-provider";
import { useI18n } from "@/lib/i18n";

const NAV = [
  { href: "/inicio", key: "nav.home", icon: LayoutDashboard },
  { href: "/calendario", key: "nav.calendar", icon: CalendarDays },
  { href: "/alumnos", key: "nav.students", icon: GraduationCap },
  { href: "/grupos", key: "nav.groups", icon: Users },
  { href: "/agenda", key: "nav.agenda", icon: BookOpen },
  { href: "/asistencia", key: "nav.attendance", icon: ClipboardCheck },
  { href: "/cobros", key: "nav.billing", icon: CreditCard },
  { href: "/informes", key: "nav.reports", icon: FileBarChart },
  { href: "/perfil", key: "nav.profile", icon: UserRound },
];

function NavLinks({ onNavigate }: { onNavigate?: () => void }) {
  const pathname = usePathname();
  const { t } = useI18n();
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
            {t(item.key)}
          </Link>
        );
      })}
    </nav>
  );
}

export function TeacherShell({ children }: { children: React.ReactNode }) {
  const { me, loading, logout } = useAuth();
  const { t } = useI18n();
  const router = useRouter();
  const [open, setOpen] = useState(false);

  useEffect(() => {
    if (loading) return;
    if (!me) router.replace("/login");
    else if (!isTeacher(me)) router.replace("/portal");
  }, [loading, me, router]);

  if (loading || !me || !isTeacher(me)) {
    return <div className="flex min-h-screen items-center justify-center bg-[#f0f2f5] text-slate-500">{t("state.loadingClass")}</div>;
  }

  async function onLogout() {
    await logout();
    router.replace("/login");
  }

  return (
    <div className="min-h-screen bg-[#f0f2f5]">
      <aside className="fixed inset-y-0 left-0 hidden w-64 flex-col bg-[#1a237e] py-6 text-white lg:flex">
        <div className="px-6 pb-6">
          <p className="text-xs font-semibold tracking-[0.18em] text-blue-200">{t("brand.kicker")}</p>
          <p className="mt-2 text-lg font-semibold">{t("nav.panel")}</p>
        </div>
        <NavLinks />
        <div className="mt-auto space-y-3 px-4">
          <LanguageSwitch tone="dark" />
          <Button variant="ghost" className="w-full justify-start text-blue-50 hover:bg-white/10 hover:text-white" onClick={onLogout}>
            <LogOut className="size-4" />
            {t("nav.logout")}
          </Button>
        </div>
      </aside>
      <div className="lg:pl-64">
        <header className="sticky top-0 z-20 flex items-center justify-between border-b border-slate-200 bg-white/90 px-4 py-3 backdrop-blur lg:px-8">
          <div className="flex items-center gap-3">
            <Button variant="outline" size="icon" className="lg:hidden" onClick={() => setOpen(true)} aria-label={t("nav.menu")}>
              <Menu className="size-4" />
            </Button>
            <div>
              <p className="text-sm font-medium text-slate-800">{me.displayName}</p>
              <p className="text-xs text-slate-500">{me.email}</p>
            </div>
          </div>
          <div className="flex items-center gap-2">
            <LanguageSwitch />
            <Button variant="outline" className="lg:hidden" onClick={onLogout}>
              {t("nav.exit")}
            </Button>
          </div>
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
