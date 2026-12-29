"use client";

import { createContext, useContext, useEffect, useMemo, useState } from "react";
import { currentLocale, LOCALE_STORAGE_KEY } from "@/lib/locale";
import { Locale, translate } from "@/lib/messages";

type LanguageContextValue = {
  locale: Locale;
  setLocale: (locale: Locale) => void;
  t: (key: string) => string;
};

const LanguageContext = createContext<LanguageContextValue | null>(null);

export function LanguageProvider({ children }: { children: React.ReactNode }) {
  const [locale, setLocaleState] = useState<Locale>("en");

  useEffect(() => {
    const saved = currentLocale();
    setLocaleState(saved);
    document.documentElement.lang = saved;
  }, []);

  const value = useMemo<LanguageContextValue>(
    () => ({
      locale,
      setLocale(next) {
        setLocaleState(next);
        window.localStorage.setItem(LOCALE_STORAGE_KEY, next);
        document.documentElement.lang = next;
      },
      t(key) {
        return translate(locale, key);
      },
    }),
    [locale],
  );

  return <LanguageContext.Provider value={value}>{children}</LanguageContext.Provider>;
}

export function useI18n() {
  const value = useContext(LanguageContext);
  if (!value) throw new Error("useI18n");
  return value;
}
