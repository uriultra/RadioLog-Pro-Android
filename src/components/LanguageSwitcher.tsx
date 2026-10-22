import React from 'react';
import { motion } from 'motion/react';
import { useLanguage } from '../i18n/LanguageContext';
import { Language } from '../i18n/translations';
import { auth } from '../lib/firebase';
import { saveUserLanguagePreference } from '../services/firebaseService';

interface LanguageSwitcherProps {
  className?: string;
}

export const LanguageSwitcher: React.FC<LanguageSwitcherProps> = ({ className = '' }) => {
  const { language, setLanguage } = useLanguage();

  const handleSelectLanguage = (targetLang: Language) => {
    setLanguage(targetLang);
    if (auth.currentUser) {
      saveUserLanguagePreference(auth.currentUser.uid, targetLang).catch(() => {});
    }
  };

  return (
    <motion.div
      layout
      whileTap={{ scale: 0.96 }}
      className={`relative inline-flex items-center shrink-0 bg-slate-100/95 p-0.5 rounded-lg border border-slate-200/80 text-[11px] sm:text-xs select-none shadow-2xs ${className}`}
      dir="ltr"
    >
      {/* English */}
      <motion.button
        type="button"
        whileHover={{ scale: 1.03 }}
        whileTap={{ scale: 0.95 }}
        onClick={() => handleSelectLanguage('en')}
        className={`relative z-10 px-2 sm:px-2.5 py-0.5 sm:py-1 rounded-md font-semibold transition-colors duration-200 cursor-pointer whitespace-nowrap ${
          language === 'en'
            ? 'text-blue-900 font-bold'
            : 'text-slate-600 hover:text-slate-900'
        }`}
        aria-label="Switch to English"
      >
        {language === 'en' && (
          <motion.span
            layoutId="top-dock-language-slider"
            initial={false}
            transition={{ type: 'spring', stiffness: 500, damping: 30, mass: 0.8 }}
            className="absolute inset-0 bg-white rounded-md shadow-xs border border-blue-200/70 ring-1 ring-blue-500/10 -z-10"
          />
        )}
        <motion.span
          animate={{ scale: language === 'en' ? 1.04 : 1 }}
          transition={{ type: 'spring', stiffness: 400, damping: 25 }}
          className="relative z-10 inline-block"
        >
          <span className="hidden sm:inline">English</span>
          <span className="sm:hidden">EN</span>
        </motion.span>
      </motion.button>

      <span className="text-slate-300 text-[10px] px-0.5 select-none">|</span>

      {/* Hebrew */}
      <motion.button
        type="button"
        whileHover={{ scale: 1.03 }}
        whileTap={{ scale: 0.95 }}
        onClick={() => handleSelectLanguage('he')}
        className={`relative z-10 px-2 sm:px-2.5 py-0.5 sm:py-1 rounded-md font-semibold transition-colors duration-200 cursor-pointer whitespace-nowrap ${
          language === 'he'
            ? 'text-blue-900 font-bold'
            : 'text-slate-600 hover:text-slate-900'
        }`}
        aria-label="החלף לעברית"
      >
        {language === 'he' && (
          <motion.span
            layoutId="top-dock-language-slider"
            initial={false}
            transition={{ type: 'spring', stiffness: 500, damping: 30, mass: 0.8 }}
            className="absolute inset-0 bg-white rounded-md shadow-xs border border-blue-200/70 ring-1 ring-blue-500/10 -z-10"
          />
        )}
        <motion.span
          animate={{ scale: language === 'he' ? 1.04 : 1 }}
          transition={{ type: 'spring', stiffness: 400, damping: 25 }}
          className="relative z-10 inline-block"
        >
          עברית
        </motion.span>
      </motion.button>

      <span className="text-slate-300 text-[10px] px-0.5 select-none">|</span>

      {/* Arabic */}
      <motion.button
        type="button"
        whileHover={{ scale: 1.03 }}
        whileTap={{ scale: 0.95 }}
        onClick={() => handleSelectLanguage('ar')}
        className={`relative z-10 px-2 sm:px-2.5 py-0.5 sm:py-1 rounded-md font-semibold transition-colors duration-200 cursor-pointer whitespace-nowrap ${
          language === 'ar'
            ? 'text-blue-900 font-bold'
            : 'text-slate-600 hover:text-slate-900'
        }`}
        aria-label="التبديل إلى العربية"
      >
        {language === 'ar' && (
          <motion.span
            layoutId="top-dock-language-slider"
            initial={false}
            transition={{ type: 'spring', stiffness: 500, damping: 30, mass: 0.8 }}
            className="absolute inset-0 bg-white rounded-md shadow-xs border border-blue-200/70 ring-1 ring-blue-500/10 -z-10"
          />
        )}
        <motion.span
          animate={{ scale: language === 'ar' ? 1.04 : 1 }}
          transition={{ type: 'spring', stiffness: 400, damping: 25 }}
          className="relative z-10 inline-block"
        >
          العربية
        </motion.span>
      </motion.button>
    </motion.div>
  );
};

