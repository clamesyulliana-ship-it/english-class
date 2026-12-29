"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/components/auth-provider";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, errorMessage } from "@/lib/api";
import { useI18n } from "@/lib/i18n";
import { toast } from "sonner";

export default function ProfilePage() {
  const { me, reload, logout } = useAuth();
  const { t, locale } = useI18n();
  const router = useRouter();
  const [displayName, setDisplayName] = useState(me?.displayName || "");
  const [timezone, setTimezone] = useState(me?.timezone || "America/Montevideo");
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");

  useEffect(() => {
    if (!me) return;
    setDisplayName(me.displayName);
    setTimezone(me.timezone);
  }, [me]);

  async function saveProfile(event: FormEvent) {
    event.preventDefault();
    if (!me) return;
    try {
      await api("/me", { method: "PATCH", body: { version: me.version, displayName, timezone } });
      await reload();
      toast.success(t("profile.saved"));
    } catch (err) {
      toast.error(errorMessage(err, locale));
    }
  }

  async function changePassword(event: FormEvent) {
    event.preventDefault();
    if (!me) return;
    try {
      await api("/auth/change-password", {
        method: "POST",
        body: { version: me.version, currentPassword, newPassword },
      });
      toast.success(t("profile.changed"));
      await logout();
      router.replace("/login");
    } catch (err) {
      toast.error(errorMessage(err, locale));
    }
  }

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-semibold">{t("profile.title")}</h1>
      <div className="grid gap-4 lg:grid-cols-2">
        <Card className="shadow-sm">
          <CardHeader>
            <CardTitle>{t("profile.account")}</CardTitle>
          </CardHeader>
          <CardContent>
            <form className="space-y-3" onSubmit={saveProfile}>
              <p className="text-sm text-slate-500">{me?.email}</p>
              <div className="space-y-2">
                <Label htmlFor="displayName">{t("profile.name")}</Label>
                <Input id="displayName" value={displayName} onChange={(e) => setDisplayName(e.target.value)} />
              </div>
              <div className="space-y-2">
                <Label htmlFor="timezone">{t("profile.timezone")}</Label>
                <Input id="timezone" value={timezone} onChange={(e) => setTimezone(e.target.value)} />
              </div>
              <Button type="submit">{t("profile.save")}</Button>
            </form>
          </CardContent>
        </Card>
        <Card className="shadow-sm">
          <CardHeader>
            <CardTitle>{t("profile.password")}</CardTitle>
          </CardHeader>
          <CardContent>
            <form className="space-y-3" onSubmit={changePassword}>
              <div className="space-y-2">
                <Label htmlFor="current">{t("profile.current")}</Label>
                <Input id="current" type="password" value={currentPassword} onChange={(e) => setCurrentPassword(e.target.value)} required />
              </div>
              <div className="space-y-2">
                <Label htmlFor="next">{t("profile.next")}</Label>
                <Input id="next" type="password" minLength={12} value={newPassword} onChange={(e) => setNewPassword(e.target.value)} required />
              </div>
              <Button type="submit">{t("profile.update")}</Button>
            </form>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
