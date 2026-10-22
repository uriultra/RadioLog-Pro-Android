import React, { useState, useMemo, useRef, useEffect } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { PageId, CouncilMember, NotificationItem, Meeting, PlenarySummary } from '../types';
import { useLanguage } from '../i18n/LanguageContext';
import { formatCouncilPosition } from '../i18n/translations';
import { UserAvatar } from './UserAvatar';
import { LanguageSwitcher } from './LanguageSwitcher';
import { 
  Building2, 
  Bell, 
  Search, 
  LogOut, 
  ShieldCheck, 
  Menu, 
  X,
  CheckCircle2,
  Calendar,
  FileText,
  Settings
} from 'lucide-react';

interface HeaderProps {
  currentPage: PageId;
  onNavigate: (page: PageId) => void;
  currentUser?: CouncilMember | null;
  isLoggedIn: boolean;
  onLogout: () => void;
  onLogin: () => void;
  notifications: NotificationItem[];
  mobileMenuOpen: boolean;
  setMobileMenuOpen: (open: boolean) => void;
  onMarkNotificationAsRead?: (id: string) => void;
  meetings?: Meeting[];
  summaries?: PlenarySummary[];
  onSelectMeeting?: (meeting: Meeting) => void;
  onSelectSummary?: (summary: PlenarySummary) => void;
}

// Unicode-safe search normalization for Arabic, Hebrew, and general text
function normalizeSearchText(text: string | null | undefined): string {
  if (!text) return '';
  return text
    .toString()
    .normalize('NFKC')
    .toLowerCase()
    .replace(/[\u0591-\u05C7]/g, '') // Remove Hebrew Nikud & cantillation marks
    .replace(/[\u064B-\u065F\u0670\u0640]/g, '') // Remove Arabic Harakat / Tashkeel & Tatweel
    .replace(/[أإآٱ]/g, 'ا') // Normalize Arabic Alef variants to bare Alef
    .replace(/ة/g, 'ه') // Normalize Arabic Taa Marbuta to Haa
    .replace(/[ىئ]/g, 'ي') // Normalize Arabic Alef Maksura & Hamza on Yaa to Yaa
    .replace(/[\u200B-\u200D\uFEFF\u200E\u200F\u202A-\u202E\u2066-\u2069]/g, '') // Strip zero-width & directional marks
    .replace(/[\s\u00A0]+/g, ' ') // Normalize whitespace
    .trim();
}

function matchesQuery(targetText: string | null | undefined, normalizedQuery: string): boolean {
  if (!targetText || !normalizedQuery) return false;
  return normalizeSearchText(targetText).includes(normalizedQuery);
}

export const Header: React.FC<HeaderProps> = ({
  currentPage,
  onNavigate,
  currentUser,
  isLoggedIn,
  onLogout,
  onLogin,
  notifications,
  mobileMenuOpen,
  setMobileMenuOpen,
  onMarkNotificationAsRead,
  meetings = [],
  summaries = [],
  onSelectMeeting,
  onSelectSummary
}) => {
  const { t, language } = useLanguage();
  const [showNotifications, setShowNotifications] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [isSearchOpen, setIsSearchOpen] = useState(false);
  const searchRef = useRef<HTMLDivElement>(null);

  const getCategoryLabel = (category: string) => {
    switch (category) {
      case 'מליאה':
        return t('category.plenary');
      case 'ועדת חינוך':
        return t('category.education');
      case 'ועדת תכנון ובנייה':
        return t('category.planning');
      case 'ועדת כספים':
        return t('category.finance');
      case 'אירוע עירוני':
        return t('category.municipalEvent');
      default:
        return category;
    }
  };

  const unreadCount = notifications.filter(n => !n.read).length;

  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (searchRef.current && !searchRef.current.contains(event.target as Node)) {
        setIsSearchOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const searchResults = useMemo(() => {
    const normQ = normalizeSearchText(searchQuery);
    if (!normQ) return { meetings: [], summaries: [] };

    const matchedMeetings = meetings.filter((m) => {
      const titleMatch = matchesQuery(m.title, normQ);
      const descMatch = matchesQuery(m.description, normQ);
      const locMatch = matchesQuery(m.location, normQ);
      const rawCatMatch = matchesQuery(m.category, normQ);
      const localizedCatMatch = matchesQuery(getCategoryLabel(m.category), normQ);
      const agendaMatch = m.agenda?.some((item) => matchesQuery(item, normQ));
      return titleMatch || descMatch || locMatch || rawCatMatch || localizedCatMatch || Boolean(agendaMatch);
    });

    const matchedSummaries = summaries.filter((s) => {
      const titleMatch = matchesQuery(s.title, normQ);
      const textMatch = matchesQuery(s.summaryText, normQ);
      const topicsMatch = s.keyTopics?.some((t) => matchesQuery(t, normQ));
      const decisionsMatch = s.decisions?.some(
        (d) => matchesQuery(d.topic, normQ) || matchesQuery(d.description, normQ)
      );
      return titleMatch || textMatch || Boolean(topicsMatch) || Boolean(decisionsMatch);
    });

    return {
      meetings: matchedMeetings,
      summaries: matchedSummaries,
    };
  }, [searchQuery, meetings, summaries, t]);

  const hasResults = searchResults.meetings.length > 0 || searchResults.summaries.length > 0;

  return (
    <header className="sticky top-0 z-30 bg-white/95 backdrop-blur-md border-b border-slate-200/80 shadow-xs w-full">
      <div className="max-w-7xl mx-auto px-2.5 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between gap-2 min-h-14 sm:min-h-16 py-1.5 sm:py-2">
          
          {/* Right side in RTL: Mobile menu toggle + Municipality Logo & Title */}
          <motion.div
            key={`header-brand-${language}`}
            initial={{ opacity: 0, y: -4 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
            className="flex items-center gap-1.5 sm:gap-3 min-w-0 flex-1"
          >
            {isLoggedIn && currentPage !== 'login' && (
              <button
                onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
                className="lg:hidden p-1.5 sm:p-2 rounded-lg text-slate-600 hover:bg-slate-100 focus:outline-none focus:ring-2 focus:ring-blue-500 shrink-0"
                aria-label={t('nav.openMenu')}
              >
                {mobileMenuOpen ? <X className="w-5 h-5 sm:w-6 sm:h-6" /> : <Menu className="w-5 h-5 sm:w-6 sm:h-6" />}
              </button>
            )}

            <button 
              onClick={() => onNavigate(isLoggedIn ? 'dashboard' : 'login')}
              className="flex items-center gap-2 sm:gap-3 text-start hover:opacity-90 transition-opacity focus:outline-none min-w-0 flex-1"
            >
              <div className="w-8 h-8 sm:w-10 sm:h-10 shrink-0 rounded-xl bg-gradient-to-br from-blue-700 via-blue-800 to-indigo-900 text-white flex items-center justify-center shadow-md ring-2 ring-blue-100">
                <Building2 className="w-4 h-4 sm:w-5 sm:h-5" />
              </div>
              <div className="min-w-0 flex-1">
                <div className="flex items-center gap-1.5 sm:gap-2 min-w-0">
                  <span className="font-bold text-slate-900 tracking-tight text-xs sm:text-base lg:text-lg leading-snug line-clamp-2 sm:truncate">
                    {t('nav.portalTitle')}
                  </span>
                  <span className="bg-blue-50 text-blue-700 text-[11px] font-semibold px-2 py-0.5 rounded-full border border-blue-200/60 hidden xl:inline-block shrink-0">
                    {t('nav.portalSubtitle')}
                  </span>
                </div>
                <p className="text-[11px] sm:text-xs text-slate-500 font-normal hidden sm:block truncate">
                  {t('nav.portalDesc')}
                </p>
              </div>
            </button>
          </motion.div>

          {/* Center search (only when logged in) */}
          {isLoggedIn && currentPage !== 'login' && (
            <div ref={searchRef} className="hidden md:flex items-center max-w-xs lg:max-w-sm w-full relative shrink-0 mx-2">
            <Search className="w-4 h-4 text-slate-400 absolute right-3 pointer-events-none" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => {
                setSearchQuery(e.target.value);
                setIsSearchOpen(true);
              }}
              onFocus={() => {
                if (searchQuery.trim().length > 0) {
                  setIsSearchOpen(true);
                }
              }}
              placeholder={t('search.placeholder')}
              className="w-full pl-8 pr-9 py-1.5 text-sm bg-slate-100/80 border border-slate-200 rounded-lg text-slate-800 placeholder-slate-400 focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent transition-all text-start"
            />
            {searchQuery && (
              <button
                onClick={() => {
                  setSearchQuery('');
                  setIsSearchOpen(false);
                }}
                className="absolute left-2.5 text-slate-400 hover:text-slate-600 p-0.5 rounded-full"
                title={t('search.clear')}
              >
                <X className="w-3.5 h-3.5" />
              </button>
            )}

            {/* Search Results Dropdown */}
            <AnimatePresence>
              {isSearchOpen && searchQuery.trim().length > 0 && (
                <motion.div
                  initial={{ opacity: 0, y: -8, scale: 0.97 }}
                  animate={{ opacity: 1, y: 0, scale: 1 }}
                  exit={{ opacity: 0, y: -8, scale: 0.97 }}
                  transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
                  className="absolute top-full right-0 left-0 mt-2 bg-white rounded-xl shadow-xl border border-slate-200 py-2 z-50 max-h-96 overflow-y-auto text-right"
                >
                  {!hasResults ? (
                    <div className="px-4 py-3 text-center text-xs sm:text-sm text-slate-500 font-medium">
                      {t('search.noResults')}
                    </div>
                  ) : (
                    <>
                      {searchResults.meetings.length > 0 && (
                        <div className="mb-1">
                          <div className="px-3 py-1.5 text-xs font-bold text-slate-600 bg-slate-50 flex items-center gap-1.5 border-y border-slate-100">
                            <Calendar className="w-3.5 h-3.5 text-blue-600" />
                            <span>{t('search.meetingsCount')} ({searchResults.meetings.length})</span>
                          </div>
                          <div className="divide-y divide-slate-100">
                            {searchResults.meetings.map((m) => (
                              <button
                                key={m.id}
                                onClick={() => {
                                  if (onSelectMeeting) {
                                    onSelectMeeting(m);
                                  } else {
                                    onNavigate('calendar');
                                  }
                                  setSearchQuery('');
                                  setIsSearchOpen(false);
                                }}
                                className="w-full text-right px-3.5 py-2.5 hover:bg-blue-50/60 transition-colors flex flex-col gap-0.5 group cursor-pointer"
                              >
                                <span className="text-xs font-bold text-slate-800 group-hover:text-blue-700 transition-colors">
                                  {m.title}
                                </span>
                                <div className="flex items-center gap-2 text-[11px] text-slate-500">
                                  <span>{getCategoryLabel(m.category)}</span>
                                  <span>•</span>
                                  <span>{m.date}</span>
                                  {m.location && (
                                    <>
                                      <span>•</span>
                                      <span className="truncate">{m.location}</span>
                                    </>
                                  )}
                                </div>
                              </button>
                            ))}
                          </div>
                        </div>
                      )}

                      {searchResults.summaries.length > 0 && (
                        <div>
                          <div className="px-3 py-1.5 text-xs font-bold text-slate-600 bg-slate-50 flex items-center gap-1.5 border-y border-slate-100">
                            <FileText className="w-3.5 h-3.5 text-indigo-600" />
                            <span>{t('search.summariesCount')} ({searchResults.summaries.length})</span>
                          </div>
                          <div className="divide-y divide-slate-100">
                            {searchResults.summaries.map((s) => (
                              <button
                                key={s.id}
                                onClick={() => {
                                  if (onSelectSummary) {
                                    onSelectSummary(s);
                                  } else {
                                    onNavigate('summaries');
                                  }
                                  setSearchQuery('');
                                  setIsSearchOpen(false);
                                }}
                                className="w-full text-right px-3.5 py-2.5 hover:bg-indigo-50/60 transition-colors flex flex-col gap-0.5 group cursor-pointer"
                              >
                                <span className="text-xs font-bold text-slate-800 group-hover:text-indigo-700 transition-colors">
                                  {s.title}
                                </span>
                                <div className="flex items-center gap-2 text-[11px] text-slate-500">
                                  <span>{t('search.meetingNum')} {s.meetingNumber}</span>
                                  <span>•</span>
                                  <span>{s.date}</span>
                                </div>
                              </button>
                            ))}
                          </div>
                        </div>
                      )}
                    </>
                  )}
                </motion.div>
              )}
            </AnimatePresence>
          </div>
          )}

          {/* Right/End side: Settings + Notifications + User profile & Logout */}
          <div className="flex items-center gap-1 sm:gap-2.5 shrink-0">
            {isLoggedIn && currentUser ? (
              <>
                {/* Settings button */}
                <button
                  onClick={() => onNavigate('settings')}
                  className={`p-1.5 sm:p-2 rounded-lg transition-colors focus:outline-none focus:ring-2 focus:ring-blue-500 ${
                    currentPage === 'settings'
                      ? 'bg-blue-50 text-blue-700'
                      : 'text-slate-600 hover:bg-slate-100'
                  }`}
                  title={language === 'ar' ? 'الإعدادات' : language === 'he' ? 'הגדרות' : 'Settings'}
                >
                  <Settings className="w-4 h-4 sm:w-5 sm:h-5" />
                </button>

                {/* Notifications dropdown */}
                <div className="relative shrink-0">
                  <button
                    onClick={() => setShowNotifications(!showNotifications)}
                    className="p-1.5 sm:p-2 rounded-lg text-slate-600 hover:bg-slate-100 relative focus:outline-none focus:ring-2 focus:ring-blue-500"
                    title={t('notifications.title')}
                  >
                    <Bell className="w-4 h-4 sm:w-5 sm:h-5" />
                    {unreadCount > 0 && (
                      <span className="absolute top-0.5 right-0.5 w-4 h-4 bg-rose-600 text-white text-[10px] font-bold rounded-full flex items-center justify-center border-2 border-white">
                        {unreadCount}
                      </span>
                    )}
                  </button>

                  {/* Dropdown panel */}
                  <AnimatePresence>
                    {showNotifications && (
                      <motion.div
                        initial={{ opacity: 0, y: -8, scale: 0.96 }}
                        animate={{ opacity: 1, y: 0, scale: 1 }}
                        exit={{ opacity: 0, y: -8, scale: 0.96 }}
                        transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
                        className="fixed inset-x-3 top-16 sm:absolute sm:inset-x-auto sm:top-full sm:left-0 sm:mt-2 sm:w-96 bg-white rounded-xl shadow-xl border border-slate-200 py-2 z-50"
                      >
                        <div className="px-4 py-2.5 border-b border-slate-100 flex items-center justify-between gap-2">
                          <h4 className="font-bold text-sm text-slate-900 flex items-center gap-1.5">
                            <Bell className="w-4 h-4 text-blue-600 shrink-0" />
                            <span className="truncate">{t('notifications.title')}</span>
                          </h4>
                          <span className="text-xs bg-blue-50 text-blue-700 px-2 py-0.5 rounded-full font-medium shrink-0">
                            {notifications.length} {t('notifications.countLabel')}
                          </span>
                        </div>
                        
                        <div className="max-h-80 overflow-y-auto divide-y divide-slate-100">
                          {notifications.length > 0 ? (
                            notifications.map((item) => (
                              <div 
                                key={item.id} 
                                className={`p-3.5 hover:bg-slate-50 transition-colors cursor-pointer ${!item.read ? 'bg-blue-50/40' : ''}`}
                                onClick={() => {
                                  if (onMarkNotificationAsRead) onMarkNotificationAsRead(item.id);
                                  if (item.type === 'attendance') onNavigate('attendance');
                                  if (item.type === 'summary') onNavigate('summaries');
                                  if (item.type === 'meeting') onNavigate('calendar');
                                  setShowNotifications(false);
                                }}
                              >
                                <div className="flex items-start gap-2.5">
                                  <div className="mt-0.5 shrink-0">
                                    {item.type === 'attendance' && <CheckCircle2 className="w-4 h-4 text-amber-600" />}
                                    {item.type === 'summary' && <FileText className="w-4 h-4 text-blue-600" />}
                                    {item.type === 'meeting' && <Calendar className="w-4 h-4 text-indigo-600" />}
                                  </div>
                                  <div className="flex-1 min-w-0">
                                    <p className="text-xs font-bold text-slate-900 flex items-center justify-between gap-2">
                                      <span className="truncate">{item.title}</span>
                                      <span className="text-[10px] text-slate-400 font-normal shrink-0">{item.date}</span>
                                    </p>
                                    <p className="text-xs text-slate-600 mt-1 leading-relaxed break-words">{item.message}</p>
                                  </div>
                                </div>
                              </div>
                            ))
                          ) : (
                            <div className="p-6 text-center text-xs text-slate-500 font-medium">
                              {t('notifications.empty')}
                            </div>
                          )}
                        </div>
                        
                        <div className="px-4 py-2 border-t border-slate-100 text-center bg-slate-50/50">
                          <button 
                            onClick={() => setShowNotifications(false)}
                            className="text-xs text-blue-600 hover:text-blue-800 font-medium"
                          >
                            {t('notifications.close')}
                          </button>
                        </div>
                      </motion.div>
                    )}
                  </AnimatePresence>
                </div>

                {/* User Info Chip */}
                <div className="hidden sm:flex items-center gap-2.5 px-2 border-s border-slate-200">
                  <UserAvatar
                    name={currentUser.name}
                    avatarUrl={currentUser.avatar}
                    size="md"
                    className="ring-2 ring-blue-100"
                  />
                  <div className="text-start">
                    <div className="text-xs font-bold text-slate-900 flex items-center gap-1">
                      <span className="truncate max-w-[110px]">{currentUser.name}</span>
                      {currentUser.isAdmin && (
                        <ShieldCheck className="w-3.5 h-3.5 text-blue-600 inline shrink-0" title={t('role.admin')} />
                      )}
                    </div>
                    <div className="text-[11px] text-slate-500 max-w-[140px] truncate">
                      {formatCouncilPosition(currentUser.council_position, currentUser.custom_position, t) || (
                        currentUser.isAdmin ? t('role.admin') : t('role.member')
                      )}
                    </div>
                  </div>
                </div>

                {/* Logout Button */}
                <button
                  onClick={onLogout}
                  className="flex items-center gap-1.5 text-xs font-medium text-slate-600 hover:text-rose-600 hover:bg-rose-50 p-1.5 sm:px-2.5 sm:py-1.5 rounded-lg border border-slate-200/80 transition-colors shrink-0"
                  title={t('btn.logout')}
                >
                  <LogOut className="w-4 h-4 shrink-0" />
                  <span className="hidden sm:inline">{t('btn.logout')}</span>
                </button>
              </>
            ) : (
              <LanguageSwitcher />
            )}
          </div>

        </div>
      </div>
    </header>
  );
};
