import React, { useState } from 'react';
import { motion } from 'motion/react';
import {
  Globe,
  Sun,
  Moon,
  Monitor,
  Check,
  User,
  ShieldCheck,
  CheckCircle2
} from 'lucide-react';
import { CouncilMember, ThemeMode } from '../types';
import { useLanguage } from '../i18n/LanguageContext';
import { Language, formatCouncilPosition } from '../i18n/translations';
import {
  saveUserLanguagePreference,
  saveUserThemePreference
} from '../services/firebaseService';
import { UserAvatar } from './UserAvatar';

interface SettingsViewProps {
  currentUser: CouncilMember;
  onUpdateUserPreferences?: (updates: Partial<CouncilMember>) => void;
}

export const SettingsView: React.FC<SettingsViewProps> = ({
  currentUser,
  onUpdateUserPreferences
}) => {
  const { language, setLanguage, themeMode, resolvedTheme, setThemeMode, t } = useLanguage();
  const [savingStatus, setSavingStatus] = useState<'idle' | 'saving' | 'saved'>('idle');

  const triggerSavedBadge = () => {
    setSavingStatus('saved');
    setTimeout(() => {
      setSavingStatus('idle');
    }, 2500);
  };

  const handleLanguageChange = async (newLang: Language) => {
    setLanguage(newLang);
    setSavingStatus('saving');
    if (onUpdateUserPreferences) {
      onUpdateUserPreferences({ preferred_language: newLang });
    }
    await saveUserLanguagePreference(currentUser.id, newLang);
    triggerSavedBadge();
  };

  const handleThemeChange = async (newTheme: ThemeMode) => {
    setThemeMode(newTheme);
    setSavingStatus('saving');
    if (onUpdateUserPreferences) {
      onUpdateUserPreferences({ theme_preference: newTheme });
    }
    await saveUserThemePreference(currentUser.id, newTheme);
    triggerSavedBadge();
  };

  const copy = {
    pageTitle:
      language === 'ar'
        ? 'الإعدادات والتفضيلات'
        : language === 'he'
        ? 'הגדרות והעדפות אישיות'
        : 'Settings & Preferences',
    pageSubtitle:
      language === 'ar'
        ? 'إدارة لغة الواجهة ومظهر العرض وإعدادات الحساب.'
        : language === 'he'
        ? 'ניהול שפת הממשק, ערכת הנושא (בהיר / כהה / מערכת) והגדרות החשבון.'
        : 'Manage your interface language, display theme (Light, Dark, System Default), and account settings.',
    savedBadge:
      language === 'ar'
        ? 'تم الحفظ في قاعدة البيانات'
        : language === 'he'
        ? 'נשמר במסד הנתונים'
        : 'Saved to database',
    savingBadge:
      language === 'ar'
        ? 'جاري الحفظ...'
        : language === 'he'
        ? 'שומר במסד הנתונים...'
        : 'Saving to database...',
    langSectionTitle:
      language === 'ar'
        ? 'لغة الواجهة'
        : language === 'he'
        ? 'שפת ממשק המערכת'
        : 'Interface Language',
    langSectionDesc:
      language === 'ar'
        ? 'اختر اللغة المفضلة لديك. سيتم تطبيقها وحفظها لحسابك في كل مرة تقوم فيها بتسجيل الدخول.'
        : language === 'he'
        ? 'בחרו את שפת התצוגה המועדפת עליכם. הבחירה תישמר בחשבונכם במסד הנתונים ותיטען אוטומטית בכל התחברות.'
        : 'Select your preferred portal language. Your choice is saved to your account in the database and restored whenever you sign in.',
    themeSectionTitle:
      language === 'ar'
        ? 'المظهر ووضع العرض'
        : language === 'he'
        ? 'מראה ותצוגה (מצב תאורה)'
        : 'Appearance & Theme',
    themeSectionDesc:
      language === 'ar'
        ? 'اختر بين الوضع الفاتح، الوضع الداكن، أو مطابقة إعدادات النظام التلقائية لجهازك.'
        : language === 'he'
        ? 'בחרו בין מצב בהיר, מצב כהה או התאמה אוטומטית להגדרות ברירת המחדל של המכשיר שלכם.'
        : 'Switch between Light mode, Dark mode, or automatically match your device system setting.',
    lightTitle:
      language === 'ar' ? 'الوضع الفاتح' : language === 'he' ? 'מצב בהיר' : 'Light Mode',
    lightDesc:
      language === 'ar'
        ? 'خلفية فاتحة واضحة ومريحة للقراءة النهارية'
        : language === 'he'
        ? 'תצוגה בהירה ונקייה לעבודה יומיומית'
        : 'Clean, bright surfaces optimized for daytime clarity',
    darkTitle:
      language === 'ar' ? 'الوضع الداكن' : language === 'he' ? 'מצב כהה' : 'Dark Mode',
    darkDesc:
      language === 'ar'
        ? 'ألوان داكنة مريحة للعين في الإضاءة المنخفضة'
        : language === 'he'
        ? 'גוונים כהים המפחיתים עומס על העיניים בתאורה נמוכה'
        : 'Deep slate surfaces designed for low-light comfort',
    systemTitle:
      language === 'ar'
        ? 'افتراضي النظام'
        : language === 'he'
        ? 'ברירת מחדל של המערכת'
        : 'System Default',
    systemDesc:
      language === 'ar'
        ? 'يتبع إعدادات المظهر في نظام التشغيل تلقائياً'
        : language === 'he'
        ? 'מתאים את עצמו אוטומטית להגדרת המכשיר או הדפדפן'
        : 'Automatically switches between light and dark based on your OS',
    profileSectionTitle:
      language === 'ar'
        ? 'ملف التعريف والحساب'
        : language === 'he'
        ? 'פרטי חשבון ופרופיל'
        : 'Account Profile',
    profileSectionDesc:
      language === 'ar'
        ? 'تفاصيل المستخدم الحالي والدور في المجلس.'
        : language === 'he'
        ? 'פרטי המשתמש המחובר, תפקיד במועצה והרשאות.'
        : 'Current user details, council role, and permissions.'
  };

  const languageOptions: {
    code: Language;
    nativeName: string;
    englishName: string;
    directionLabel: string;
  }[] = [
    {
      code: 'en',
      nativeName: 'English',
      englishName:
        language === 'he'
          ? 'אנגלית (ברירת מחדל)'
          : language === 'ar'
          ? 'الإنجليزية (الافتراضية)'
          : 'English (Default)',
      directionLabel: 'LTR'
    },
    {
      code: 'he',
      nativeName: 'עברית',
      englishName: language === 'he' ? 'עברית' : language === 'ar' ? 'العبرية' : 'Hebrew',
      directionLabel: 'RTL'
    },
    {
      code: 'ar',
      nativeName: 'العربية',
      englishName: language === 'he' ? 'ערבית' : language === 'ar' ? 'العربية' : 'Arabic',
      directionLabel: 'RTL'
    }
  ];

  const themeOptions: {
    mode: ThemeMode;
    title: string;
    description: string;
    icon: React.FC<{ className?: string }>;
  }[] = [
    {
      mode: 'light',
      title: copy.lightTitle,
      description: copy.lightDesc,
      icon: Sun
    },
    {
      mode: 'dark',
      title: copy.darkTitle,
      description: copy.darkDesc,
      icon: Moon
    },
    {
      mode: 'system',
      title: copy.systemTitle,
      description: copy.systemDesc,
      icon: Monitor
    }
  ];


  return (
    <div className="space-y-6 pb-12 max-w-4xl mx-auto">
      {/* Header Banner */}
      <div className="bg-white border border-slate-200/80 rounded-2xl p-5 sm:p-6 shadow-xs flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-xl sm:text-2xl font-bold text-slate-900 tracking-tight">
            {copy.pageTitle}
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-1 max-w-2xl leading-relaxed">
            {copy.pageSubtitle}
          </p>
        </div>

        {savingStatus !== 'idle' && (
          <motion.div
            initial={{ opacity: 0, scale: 0.95 }}
            animate={{ opacity: 1, scale: 1 }}
            className="inline-flex items-center gap-2 px-3 py-1.5 rounded-lg bg-emerald-50 text-emerald-700 border border-emerald-200 text-xs font-semibold shrink-0 self-start sm:self-center"
          >
            <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
            <span>{savingStatus === 'saving' ? copy.savingBadge : copy.savedBadge}</span>
          </motion.div>
        )}
      </div>

      {/* Section 1: Interface Language */}
      <section className="bg-white border border-slate-200/80 rounded-2xl p-5 sm:p-6 shadow-xs space-y-4">
        <div className="flex items-start gap-3">
          <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-700 flex items-center justify-center shrink-0 border border-blue-200/60">
            <Globe className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-base sm:text-lg font-bold text-slate-900">
              {copy.langSectionTitle}
            </h2>
            <p className="text-xs sm:text-sm text-slate-500 mt-0.5 leading-relaxed">
              {copy.langSectionDesc}
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3.5 pt-2">
          {languageOptions.map((opt) => {
            const isSelected = language === opt.code;
            return (
              <button
                key={opt.code}
                type="button"
                onClick={() => handleLanguageChange(opt.code)}
                className={`relative flex flex-col justify-between p-4 rounded-xl border text-start transition-all cursor-pointer ${
                  isSelected
                    ? 'border-blue-600 bg-blue-50/50 ring-2 ring-blue-500/20'
                    : 'border-slate-200 hover:border-slate-300 hover:bg-slate-50/70'
                }`}
              >
                <div className="flex items-center justify-between gap-2 w-full">
                  <span className="text-base font-bold text-slate-900">{opt.nativeName}</span>
                  <div
                    className={`w-5 h-5 rounded-full flex items-center justify-center border transition-colors ${
                      isSelected
                        ? 'bg-blue-600 border-blue-600 text-white'
                        : 'border-slate-300 bg-white'
                    }`}
                  >
                    {isSelected && <Check className="w-3 h-3 stroke-[3]" />}
                  </div>
                </div>

                <div className="mt-3 pt-2.5 border-t border-slate-200/60 flex items-center justify-between text-xs text-slate-500">
                  <span>{opt.englishName}</span>
                  <span className="font-mono text-[11px] text-slate-400">{opt.directionLabel}</span>
                </div>
              </button>
            );
          })}
        </div>
      </section>

      {/* Section 2: Appearance / Theme Mode (Light / Dark / System Default) */}
      <section className="bg-white border border-slate-200/80 rounded-2xl p-5 sm:p-6 shadow-xs space-y-4">
        <div className="flex items-start gap-3">
          <div className="w-10 h-10 rounded-xl bg-indigo-50 text-indigo-700 flex items-center justify-center shrink-0 border border-indigo-200/60">
            {resolvedTheme === 'dark' ? (
              <Moon className="w-5 h-5" />
            ) : (
              <Sun className="w-5 h-5" />
            )}
          </div>
          <div>
            <h2 className="text-base sm:text-lg font-bold text-slate-900">
              {copy.themeSectionTitle}
            </h2>
            <p className="text-xs sm:text-sm text-slate-500 mt-0.5 leading-relaxed">
              {copy.themeSectionDesc}
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 pt-2">
          {themeOptions.map((opt) => {
            const Icon = opt.icon;
            const isSelected = themeMode === opt.mode;

            return (
              <button
                key={opt.mode}
                type="button"
                onClick={() => handleThemeChange(opt.mode)}
                className={`group relative flex flex-col justify-between rounded-xl border p-4 text-start transition-all cursor-pointer ${
                  isSelected
                    ? 'border-blue-600 bg-blue-50/40 ring-2 ring-blue-500/20'
                    : 'border-slate-200 hover:border-slate-300 hover:bg-slate-50/60'
                }`}
              >
                {/* Visual Theme Miniature Preview */}
                <div className="w-full h-24 rounded-lg border border-slate-200/80 overflow-hidden mb-3.5 relative">
                  {opt.mode === 'light' && (
                    <div className="w-full h-full bg-[#f8fafc] p-2.5 flex flex-col gap-1.5">
                      <div className="h-3 w-full bg-white rounded border border-slate-200 flex items-center px-1.5 gap-1">
                        <div className="w-2 h-2 rounded-full bg-blue-600" />
                        <div className="h-1.5 w-12 bg-slate-300 rounded" />
                      </div>
                      <div className="flex-1 grid grid-cols-3 gap-1.5">
                        <div className="col-span-1 bg-white rounded border border-slate-200 p-1 space-y-1">
                          <div className="h-1.5 w-full bg-blue-100 rounded" />
                          <div className="h-1.5 w-3/4 bg-slate-200 rounded" />
                        </div>
                        <div className="col-span-2 bg-white rounded border border-slate-200 p-1.5 space-y-1.5">
                          <div className="h-2 w-2/3 bg-slate-800 rounded" />
                          <div className="h-1.5 w-full bg-slate-200 rounded" />
                          <div className="h-1.5 w-4/5 bg-slate-200 rounded" />
                        </div>
                      </div>
                    </div>
                  )}

                  {opt.mode === 'dark' && (
                    <div className="w-full h-full bg-[#0f172a] p-2.5 flex flex-col gap-1.5">
                      <div className="h-3 w-full bg-[#1e293b] rounded border border-slate-700 flex items-center px-1.5 gap-1">
                        <div className="w-2 h-2 rounded-full bg-blue-500" />
                        <div className="h-1.5 w-12 bg-slate-600 rounded" />
                      </div>
                      <div className="flex-1 grid grid-cols-3 gap-1.5">
                        <div className="col-span-1 bg-[#1e293b] rounded border border-slate-700 p-1 space-y-1">
                          <div className="h-1.5 w-full bg-blue-900/80 rounded" />
                          <div className="h-1.5 w-3/4 bg-slate-700 rounded" />
                        </div>
                        <div className="col-span-2 bg-[#1e293b] rounded border border-slate-700 p-1.5 space-y-1.5">
                          <div className="h-2 w-2/3 bg-slate-200 rounded" />
                          <div className="h-1.5 w-full bg-slate-700 rounded" />
                          <div className="h-1.5 w-4/5 bg-slate-700 rounded" />
                        </div>
                      </div>
                    </div>
                  )}

                  {opt.mode === 'system' && (
                    <div className="w-full h-full grid grid-cols-2">
                      <div className="bg-[#f8fafc] p-2 flex flex-col gap-1.5 border-e border-slate-300">
                        <div className="h-2.5 w-full bg-white rounded border border-slate-200" />
                        <div className="flex-1 bg-white rounded border border-slate-200 p-1 space-y-1">
                          <div className="h-1.5 w-3/4 bg-slate-700 rounded" />
                          <div className="h-1.5 w-full bg-slate-200 rounded" />
                        </div>
                      </div>
                      <div className="bg-[#0f172a] p-2 flex flex-col gap-1.5">
                        <div className="h-2.5 w-full bg-[#1e293b] rounded border border-slate-700" />
                        <div className="flex-1 bg-[#1e293b] rounded border border-slate-700 p-1 space-y-1">
                          <div className="h-1.5 w-3/4 bg-slate-200 rounded" />
                          <div className="h-1.5 w-full bg-slate-700 rounded" />
                        </div>
                      </div>
                    </div>
                  )}
                </div>

                <div>
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <Icon className="w-4 h-4 text-blue-600 shrink-0" />
                      <span className="font-bold text-sm text-slate-900">{opt.title}</span>
                    </div>
                    <div
                      className={`w-5 h-5 rounded-full flex items-center justify-center border transition-colors ${
                        isSelected
                          ? 'bg-blue-600 border-blue-600 text-white'
                          : 'border-slate-300 bg-white'
                      }`}
                    >
                      {isSelected && <Check className="w-3 h-3 stroke-[3]" />}
                    </div>
                  </div>
                  <p className="text-xs text-slate-500 mt-1.5 leading-relaxed">
                    {opt.description}
                  </p>
                </div>
              </button>
            );
          })}
        </div>
      </section>

      {/* Section 3: Account Profile Information */}
      <section className="bg-white border border-slate-200/80 rounded-2xl p-5 sm:p-6 shadow-xs space-y-4">
        <div className="flex items-center gap-3 border-b border-slate-100 pb-4">
          <div className="w-11 h-11 rounded-xl bg-blue-50 text-blue-700 flex items-center justify-center shrink-0 border border-blue-200/60 shadow-2xs">
            <User className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-base sm:text-lg font-bold text-slate-900 flex items-center gap-2">
              <span>{copy.profileSectionTitle}</span>
              {currentUser.isAdmin && (
                <span className="px-2 py-0.5 rounded-full bg-blue-100 text-blue-800 text-[11px] font-bold flex items-center gap-1">
                  <ShieldCheck className="w-3.5 h-3.5" />
                  <span>{language === 'he' ? 'מנהל/ת מערכת' : language === 'ar' ? 'مسؤول النظام' : 'Administrator'}</span>
                </span>
              )}
            </h2>
            <p className="text-xs text-slate-500 mt-0.5">
              {copy.profileSectionDesc}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-4 pt-1">
          <UserAvatar
            name={currentUser.name}
            avatarUrl={currentUser.avatar}
            size="lg"
            className="ring-2 ring-blue-100 shrink-0"
          />
          <div className="min-w-0 flex-1 space-y-1">
            <div className="flex items-center gap-2">
              <span className="font-bold text-base text-slate-900 truncate">{currentUser.name}</span>
            </div>
            <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500">
              <span className="font-medium text-slate-700">{currentUser.email}</span>
              {currentUser.phone && (
                <>
                  <span>·</span>
                  <span>{currentUser.phone}</span>
                </>
              )}
              <span>·</span>
              <span className="px-2 py-0.5 rounded-md bg-slate-100 text-slate-700 font-medium">
                {formatCouncilPosition(
                  currentUser.council_position,
                  currentUser.custom_position,
                  t
                ) || currentUser.role}
              </span>
              {currentUser.faction && (
                <>
                  <span>·</span>
                  <span>{currentUser.faction}</span>
                </>
              )}
            </div>
          </div>
        </div>
      </section>
    </div>
  );
};
