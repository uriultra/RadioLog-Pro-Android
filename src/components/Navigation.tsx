import React from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { PageId, CouncilMember } from '../types';
import { useLanguage } from '../i18n/LanguageContext';
import { formatCouncilPosition } from '../i18n/translations';
import { canAccessSecretaryAgent } from '../lib/secretaryAgentAccess';
import { UserAvatar } from './UserAvatar';
import { 
  Home, 
  Calendar as CalendarIcon, 
  CheckSquare, 
  FileText, 
  Settings, 
  ShieldCheck,
  Bot,
  Building2,
  X
} from 'lucide-react';

interface NavigationProps {
  currentPage: PageId;
  onNavigate: (page: PageId) => void;
  currentUser: CouncilMember;
  pendingCount: number;
  mobileOpen: boolean;
  onCloseMobile: () => void;
}

export const Navigation: React.FC<NavigationProps> = ({
  currentPage,
  onNavigate,
  currentUser,
  pendingCount,
  mobileOpen,
  onCloseMobile
}) => {
  const { t, language } = useLanguage();

  const getTranslatedRole = (roleStr: string) => {
    if (roleStr === 'חבר/ת מועצה' || roleStr === 'council_member') return t('role.member');
    if (roleStr === 'מנהל/ת מערכת' || roleStr === 'admin') return t('role.admin');
    if (roleStr === 'יו״ר המועצה' || roleStr === 'chairperson') return t('role.chairperson');
    return roleStr;
  };

  const navItems = [
    {
      id: 'dashboard' as PageId,
      label: t('nav.home'),
      icon: Home,
      badge: null
    },
    {
      id: 'calendar' as PageId,
      label: t('nav.calendar'),
      icon: CalendarIcon,
      badge: null
    },
    {
      id: 'attendance' as PageId,
      label: t('nav.attendance'),
      icon: CheckSquare,
      badge: pendingCount > 0 ? `${pendingCount} ${t('notifications.pendingCount')}` : null,
      badgeColor: 'bg-amber-100 text-amber-800 border-amber-200'
    },
    {
      id: 'summaries' as PageId,
      label: t('nav.summaries'),
      icon: FileText,
      badge: null
    },
    ...(canAccessSecretaryAgent(currentUser) ? [{
      id: 'secretary_agent' as PageId,
      label: t('nav.secretaryAgent'),
      icon: Bot,
      badge: t('nav.secretaryAgentBadge'),
      badgeColor: 'bg-blue-50 text-blue-700 border-blue-200'
    }] : []),
    ...(currentUser.isAdmin ? [{
      id: 'admin' as PageId,
      label: t('nav.admin'),
      icon: ShieldCheck,
      badge: t('nav.adminBadge'),
      badgeColor: 'bg-indigo-50 text-indigo-700 border-indigo-200'
    }] : []),
    {
      id: 'settings' as PageId,
      label: language === 'ar' ? 'الإعدادات' : language === 'he' ? 'הגדרות' : 'Settings',
      icon: Settings,
      badge: null
    }
  ];

  const content = (
    <div className="flex flex-col h-full bg-white border-l border-slate-200/80 shadow-xs">
      
      {/* Mobile Close Button */}
      <div className="p-4 flex items-center justify-between border-b border-slate-100 lg:hidden">
        <div className="flex items-center gap-2">
          <Building2 className="w-5 h-5 text-blue-700" />
          <span className="font-bold text-slate-900 text-sm">{t('nav.quickNav')}</span>
        </div>
        <button
          onClick={onCloseMobile}
          className="p-1 rounded-lg text-slate-500 hover:bg-slate-100"
          aria-label={t('nav.closeMenu')}
        >
          <X className="w-5 h-5" />
        </button>
      </div>

      {/* Profile summary card in sidebar */}
      <div className="p-4 m-3 rounded-2xl bg-gradient-to-br from-slate-900 via-slate-800 to-blue-950 text-white shadow-md">
        <div className="flex items-center gap-3">
          <UserAvatar
            name={currentUser.name}
            avatarUrl={currentUser.avatar}
            size="lg"
            className="ring-2 ring-blue-400/30 bg-slate-800 text-white border-slate-700"
          />
          <div className="flex-1 min-w-0">
            <h3 className="font-bold text-sm text-white truncate">{currentUser.name}</h3>
            <p className="text-xs text-blue-200/80 truncate mt-0.5">{getTranslatedRole(currentUser.role)}</p>
          </div>
        </div>
        <div className="mt-3 pt-2.5 border-t border-slate-700/60 flex items-center justify-between gap-2 text-[11px] text-slate-300">
          <span className="font-medium bg-slate-800/80 px-2 py-0.5 rounded text-blue-300 truncate min-w-0">
            {formatCouncilPosition(currentUser.council_position, currentUser.custom_position, t) || getTranslatedRole(currentUser.role)}
          </span>
          <span className="flex items-center gap-1 text-emerald-400 font-semibold shrink-0">
            <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-pulse"></span>
            {t('status.online')}
          </span>
        </div>
      </div>

      {/* Main Nav Items */}
      <nav className="flex-1 px-3 py-2 space-y-1.5 overflow-y-auto">
        <div className="px-3 py-1.5 text-[11px] font-bold tracking-wider text-slate-400 uppercase">
          {t('nav.mainMenu')}
        </div>

        {navItems.map((item) => {
          const Icon = item.icon;
          const isActive = currentPage === item.id;

          return (
            <button
              key={item.id}
              onClick={() => {
                onNavigate(item.id);
                onCloseMobile();
              }}
              className={`w-full flex items-center justify-between gap-2 px-3.5 py-3 rounded-xl font-medium text-sm transition-all group ${
                isActive
                  ? 'bg-blue-700 text-white shadow-md shadow-blue-700/20 font-bold'
                  : 'text-slate-700 hover:bg-slate-100/80 hover:text-blue-900'
              }`}
            >
              <div className="flex items-center gap-3 min-w-0">
                <Icon
                  className={`w-5 h-5 shrink-0 transition-transform group-hover:scale-105 ${
                    isActive ? 'text-white' : 'text-slate-500 group-hover:text-blue-700'
                  }`}
                />
                <span className="truncate">{item.label}</span>
              </div>

              {item.badge && (
                <span
                  className={`text-[11px] font-bold px-2 py-0.5 rounded-full border shrink-0 whitespace-nowrap ${
                    isActive
                      ? 'bg-white/20 text-white border-white/30'
                      : item.badgeColor || 'bg-slate-100 text-slate-700 border-slate-200'
                  }`}
                >
                  {item.badge}
                </span>
              )}
            </button>
          );
        })}
      </nav>

      {/* Footer info */}
      <div className="p-3 border-t border-slate-100 text-[11px] text-slate-400 text-center">
        {t('nav.footerVersion')}
      </div>

    </div>
  );

  return (
    <>
      {/* Desktop Persistent Sidebar */}
      <aside className="hidden lg:block w-64 shrink-0 h-[calc(100vh-4rem)] sticky top-16">
        {content}
      </aside>

      {/* Mobile Drawer Overlay */}
      <AnimatePresence>
        {mobileOpen && (
          <div className="fixed inset-0 z-40 lg:hidden flex">
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.2 }}
              className="fixed inset-0 bg-slate-900/60 backdrop-blur-xs"
              onClick={onCloseMobile}
            />
            <motion.div
              initial={{ x: '100%' }}
              animate={{ x: 0 }}
              exit={{ x: '100%' }}
              transition={{ duration: 0.25, ease: [0.16, 1, 0.3, 1] }}
              className="relative flex-1 max-w-[85vw] sm:max-w-xs w-full bg-white h-full z-50 shadow-2xl"
            >
              {content}
            </motion.div>
          </div>
        )}
      </AnimatePresence>
    </>
  );
};
