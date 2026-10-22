import React, { createContext, useContext, useState, useEffect, ReactNode } from 'react';
import { Language, TranslationKey, translations } from './translations';
import { ThemeMode } from '../types';

interface LanguageContextType {
  language: Language;
  setLanguage: (lang: Language) => void;
  themeMode: ThemeMode;
  resolvedTheme: 'light' | 'dark';
  setThemeMode: (mode: ThemeMode) => void;
  setAccountContext: (
    accountIdentifier: string | null,
    preferredLang?: Language,
    preferredTheme?: ThemeMode
  ) => void;
  t: (key: TranslationKey | string, defaultText?: string) => string;
}

const LanguageContext = createContext<LanguageContextType | undefined>(undefined);

function getSystemDarkPreference(): boolean {
  if (typeof window === 'undefined' || !window.matchMedia) return false;
  return window.matchMedia('(prefers-color-scheme: dark)').matches;
}

export const LanguageProvider: React.FC<{ children: ReactNode }> = ({ children }) => {
  // Default language is English when a user enters the website
  const [language, setLanguageState] = useState<Language>('en');
  const [themeMode, setThemeModeState] = useState<ThemeMode>('system');
  const [systemIsDark, setSystemIsDark] = useState<boolean>(() => getSystemDarkPreference());

  useEffect(() => {
    if (typeof window === 'undefined' || !window.matchMedia) return;
    const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');
    const handleChange = (e: MediaQueryListEvent) => {
      setSystemIsDark(e.matches);
    };
    mediaQuery.addEventListener('change', handleChange);
    return () => mediaQuery.removeEventListener('change', handleChange);
  }, []);

  const resolvedTheme: 'light' | 'dark' =
    themeMode === 'system' ? (systemIsDark ? 'dark' : 'light') : themeMode;

  useEffect(() => {
    const root = document.documentElement;
    if (resolvedTheme === 'dark') {
      root.classList.add('dark');
      root.setAttribute('data-theme', 'dark');
    } else {
      root.classList.remove('dark');
      root.setAttribute('data-theme', 'light');
    }
  }, [resolvedTheme]);

  const setLanguage = (lang: Language) => {
    const validLang: Language = lang === 'ar' || lang === 'he' || lang === 'en' ? lang : 'en';
    setLanguageState(validLang);
  };

  const setThemeMode = (mode: ThemeMode) => {
    const validMode: ThemeMode =
      mode === 'light' || mode === 'dark' || mode === 'system' ? mode : 'system';
    setThemeModeState(validMode);
  };

  const setAccountContext = (
    accountIdentifier: string | null,
    preferredLang?: Language,
    preferredTheme?: ThemeMode
  ) => {
    if (accountIdentifier) {
      if (preferredLang === 'en' || preferredLang === 'he' || preferredLang === 'ar') {
        setLanguageState(preferredLang);
      }
      if (preferredTheme === 'light' || preferredTheme === 'dark' || preferredTheme === 'system') {
        setThemeModeState(preferredTheme);
      }
    } else {
      // Reset to English when logged out / on login page
      setLanguageState('en');
    }
  };

  useEffect(() => {
    // English is LTR; Hebrew and Arabic are RTL
    document.documentElement.dir = language === 'en' ? 'ltr' : 'rtl';
    document.documentElement.lang = language;
  }, [language]);

  const t = (key: TranslationKey | string, defaultText?: string): string => {
    const langDict = translations[language] as Record<string, string> | undefined;
    if (langDict && langDict[key]) {
      return langDict[key];
    }
    // Fallback to English, then Hebrew
    const enDict = translations.en as Record<string, string>;
    if (enDict && enDict[key]) {
      return enDict[key];
    }
    const hebrewDict = translations.he as Record<string, string>;
    if (hebrewDict[key]) {
      return hebrewDict[key];
    }
    return defaultText || key;
  };

  return (
    <LanguageContext.Provider
      value={{
        language,
        setLanguage,
        themeMode,
        resolvedTheme,
        setThemeMode,
        setAccountContext,
        t
      }}
    >
      {children}
    </LanguageContext.Provider>
  );
};

export const useLanguage = (): LanguageContextType => {
  const context = useContext(LanguageContext);
  if (!context) {
    throw new Error('useLanguage must be used within a LanguageProvider');
  }
  return context;
};
