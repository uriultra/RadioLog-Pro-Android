import React, { useState, useEffect, useCallback } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { onAuthStateChanged, signOut } from 'firebase/auth';
import { PageId, AttendanceStatus, ActualAttendanceStatus, CouncilMember, Meeting, PlenarySummary, AttendanceRecord } from './types';

import { Header } from './components/Header';
import { Navigation } from './components/Navigation';
import { LoginView } from './components/LoginView';
import { DashboardView } from './components/DashboardView';
import { CalendarView } from './components/CalendarView';
import { AttendanceView } from './components/AttendanceView';
import { PlenarySummariesView } from './components/PlenarySummariesView';
import { AdminView } from './components/AdminView';
import { SecretaryAgentView } from './components/SecretaryAgentView';
import { SettingsView } from './components/SettingsView';
import { canAccessSecretaryAgent } from './lib/secretaryAgentAccess';
import {
  getUpcomingMeetings,
  sortMeetingsChronologically,
  isRsvpWindowOpen
} from './lib/meetingUtils';
import { useLanguage } from './i18n/LanguageContext';

import { auth, isFirebaseConfigured } from './lib/firebase';
import {
  getProfilesFromFirebase,
  getMeetingsFromFirebase,
  getAttendanceResponsesFromFirebase,
  getPlenarySummariesFromFirebase,
  subscribeToProfiles,
  subscribeToMeetings,
  subscribeToAttendanceResponses,
  subscribeToPlenarySummaries,
  upsertAttendanceInFirebase,
  upsertActualAttendanceInFirebase,
  insertMeetingInFirebase,
  insertPlenarySummaryInFirebase,
  getUserProfileFromFirebase,
  updateMeetingInFirebase,
  deleteMeetingInFirebase,
  updatePlenarySummaryInFirebase,
  deletePlenarySummaryInFirebase,
  updateProfileInFirebase,
  deleteProfileInFirebase,
  saveUserReadNotifications,
  isMainAdminEmail
} from './services/firebaseService';

export default function App() {
  const { language, setAccountContext, t } = useLanguage();
  const [currentPage, setCurrentPage] = useState<PageId>('dashboard');
  const [isAuthLoading, setIsAuthLoading] = useState<boolean>(true);
  const [isLoggedIn, setIsLoggedIn] = useState<boolean>(false);
  const [user, setUser] = useState<CouncilMember | null>(null);
  const [councilMembers, setCouncilMembers] = useState<CouncilMember[]>([]);
  const [mobileMenuOpen, setMobileMenuOpen] = useState<boolean>(false);

  // Dynamic state loaded from Firebase Firestore / migrated Supabase data
  const [meetings, setMeetings] = useState<Meeting[]>([]);
  const [attendanceRecords, setAttendanceRecords] = useState<AttendanceRecord[]>([]);
  const [isAttendanceLoading, setIsAttendanceLoading] = useState<boolean>(true);
  const [summaries, setSummaries] = useState<PlenarySummary[]>([]);
  const [readNotificationIds, setReadNotificationIds] = useState<Set<string>>(new Set());

  // Search selection state
  const [selectedMeetingId, setSelectedMeetingId] = useState<string | null>(null);
  const [selectedSummaryId, setSelectedSummaryId] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    if (!isLoggedIn || !user) return;
    try {
      const membersData = await getProfilesFromFirebase();
      setCouncilMembers(membersData || []);

      const meetingsData = await getMeetingsFromFirebase();
      setMeetings(sortMeetingsChronologically(meetingsData || []));

      const summariesData = await getPlenarySummariesFromFirebase();
      setSummaries(summariesData || []);
    } catch (err) {
      console.error('Data loading error:', err);
    }
  }, [isLoggedIn, user?.id]);

  // Load initial data and attach real-time database listeners whenever authenticated
  useEffect(() => {
    if (!isLoggedIn || !user) return;
    loadData();

    const unsubProfiles = subscribeToProfiles((liveMembers) => {
      setCouncilMembers(liveMembers);
    });
    const unsubMeetings = subscribeToMeetings((liveMeetings) => {
      setMeetings(liveMeetings);
    });
    const unsubSummaries = subscribeToPlenarySummaries((liveSummaries) => {
      setSummaries(liveSummaries);
    });

    return () => {
      unsubProfiles();
      unsubMeetings();
      unsubSummaries();
    };
  }, [loadData, isLoggedIn, user?.id]);

  // Monitor Firebase Auth Session
  useEffect(() => {
    if (!isFirebaseConfigured) {
      setIsAuthLoading(false);
      return;
    }

    const unsubscribe = onAuthStateChanged(auth, async (firebaseUser) => {
      try {
        if (firebaseUser) {
          const userEmail = (firebaseUser.email || '').trim();
          const isMainAdmin = isMainAdminEmail(userEmail);
          let profile = await getUserProfileFromFirebase(firebaseUser.uid, userEmail);

          if (profile) {
            if (!profile.email && userEmail) profile.email = userEmail;
            if (isMainAdmin) profile.isAdmin = true;
          } else {
            const allMembers = await getProfilesFromFirebase();
            const match = allMembers.find(
              (m) => m.email && m.email.toLowerCase() === userEmail.toLowerCase()
            );
            if (match) {
              profile = {
                ...match,
                email: match.email || userEmail,
                isAdmin: match.isAdmin || isMainAdmin
              };
            } else if (isMainAdmin) {
              profile = {
                id: firebaseUser.uid,
                name: 'מיקה אריאל מנור',
                role: 'מנהל/ת מערכת',
                council_position: 'secretary_general',
                custom_position: '',
                faction: 'הנהלת המועצה',
                avatar: firebaseUser.photoURL || '',
                email: userEmail,
                phone: '0542923060',
                isAdmin: true
              };
            }
          }

          if (profile) {
            setUser(profile);
            setIsLoggedIn(true);
            setCurrentPage((prev) => (prev === 'login' ? 'dashboard' : prev));
            setAccountContext(
              userEmail || profile.id,
              profile.preferred_language,
              profile.theme_preference
            );
            if (Array.isArray(profile.read_notifications)) {
              setReadNotificationIds(new Set(profile.read_notifications));
            } else {
              setReadNotificationIds(new Set());
            }
          } else {
            console.warn('Unauthorized user session rejected:', userEmail);
            await signOut(auth);
            setIsLoggedIn(false);
            setUser(null);
            setCurrentPage('login');
            setAccountContext(null);
          }
        } else {
          setIsLoggedIn(false);
          setUser(null);
          setCurrentPage('login');
          setAccountContext(null);
        }
      } catch (err) {
        console.error('Firebase Auth state error:', err);
        setIsLoggedIn(false);
        setUser(null);
      } finally {
        setIsAuthLoading(false);
      }
    });

    return () => {
      unsubscribe();
    };
  }, []);

  // Real-time subscription to attendance records from database whenever user or councilMembers changes
  useEffect(() => {
    if (!user || !user.id) {
      setIsAttendanceLoading(false);
      return;
    }
    let isCancelled = false;
    setIsAttendanceLoading(true);

    const profilesMap: Record<string, CouncilMember> = {};
    councilMembers.forEach((m) => {
      profilesMap[m.id] = m;
    });

    getAttendanceResponsesFromFirebase(profilesMap, user)
      .then((records) => {
        if (isCancelled) return;
        if (records) {
          setAttendanceRecords(records);
        }
      })
      .catch((err) => {
        console.error('Error fetching attendance responses:', err);
      })
      .finally(() => {
        if (!isCancelled) {
          setIsAttendanceLoading(false);
        }
      });

    const unsubAtt = subscribeToAttendanceResponses(profilesMap, (liveRecords) => {
      if (!isCancelled) {
        setAttendanceRecords(liveRecords);
        setIsAttendanceLoading(false);
      }
    });

    return () => {
      isCancelled = true;
      unsubAtt();
    };
  }, [user?.id, user?.isAdmin, councilMembers]);

  // User attendance map helper (meetingId -> status)
  const userAttendanceMap: Record<string, AttendanceStatus> = React.useMemo(() => {
    const map: Record<string, AttendanceStatus> = {};
    if (!user) return map;
    attendanceRecords.forEach((rec) => {
      if (rec.memberId === user.id) {
        map[rec.meetingId] = rec.status;
      }
    });
    return map;
  }, [attendanceRecords, user?.id]);

  // Dynamic notifications generated purely from real app data
  const notifications = React.useMemo(() => {
    const list = [];

    if (!isAttendanceLoading) {
      const upcomingInWindow = meetings.filter((m) => isRsvpWindowOpen(m));
      upcomingInWindow.forEach((m) => {
        const status = userAttendanceMap[m.id];
        if (!status || status === 'unanswered') {
          const id = `att-unanswered-${m.id}`;
          list.push({
            id,
            title: 'נדרש אישור הגעה לישיבה',
            message: `טרם אישרת הגעה לישיבת ${m.title}${m.date ? ` (${m.date})` : ''}`,
            date: m.date || 'בקרוב',
            read: readNotificationIds.has(id),
            type: 'attendance' as const
          });
        }
      });
    }

    if (summaries && summaries.length > 0) {
      const latest = summaries[0];
      const id = `summary-${latest.id}`;
      list.push({
        id,
        title: 'פורסם סיכום ישיבה חדש',
        message: `${latest.title}${latest.date ? ` (${latest.date})` : ''} - זמין לעיון בפורטל`,
        date: latest.date || 'חדש',
        read: readNotificationIds.has(id),
        type: 'summary' as const
      });
    }

    return list;
  }, [meetings, userAttendanceMap, summaries, readNotificationIds, isAttendanceLoading]);

  const handleMarkNotificationAsRead = (id: string) => {
    setReadNotificationIds((prev) => {
      const updated = new Set<string>(prev);
      updated.add(id);
      if (user && user.id) {
        saveUserReadNotifications(Array.from(updated)).catch(() => {});
      }
      return updated;
    });
  };

  const handleUpdateAttendance = (meetingId: string, status: AttendanceStatus, note?: string) => {
    if (!user) return;
    const nowStr = new Date().toISOString().slice(0, 16).replace('T', ' ');

    setAttendanceRecords((prev) => {
      const existingIdx = prev.findIndex(
        (r) => r.meetingId === meetingId && r.memberId === user.id
      );

      if (existingIdx >= 0) {
        const updated = [...prev];
        updated[existingIdx] = {
          ...updated[existingIdx],
          status,
          rsvpStatus: status,
          updatedAt: nowStr,
          note: note !== undefined ? note : updated[existingIdx].note
        };
        return updated;
      } else {
        const newRecord: AttendanceRecord = {
          meetingId,
          memberId: user.id,
          memberName: user.name,
          memberRole: user.role,
          status,
          rsvpStatus: status,
          updatedAt: nowStr,
          note
        };
        return [newRecord, ...prev];
      }
    });

    upsertAttendanceInFirebase(meetingId, user.id, status, note);
  };

  const handleUpdateActualAttendance = async (
    meetingId: string,
    memberId: string,
    actualStatus: ActualAttendanceStatus,
    actualNote?: string
  ) => {
    if (!user?.isAdmin) return;
    const nowStr = new Date().toISOString().slice(0, 16).replace('T', ' ');

    setAttendanceRecords((prev) => {
      const existingIdx = prev.findIndex(
        (r) => r.meetingId === meetingId && r.memberId === memberId
      );

      if (existingIdx >= 0) {
        const updated = [...prev];
        updated[existingIdx] = {
          ...updated[existingIdx],
          actualStatus,
          actualNote: actualNote !== undefined ? actualNote : updated[existingIdx].actualNote,
          updatedAt: nowStr
        };
        return updated;
      } else {
        const member = councilMembers.find((m) => m.id === memberId);
        const newRecord: AttendanceRecord = {
          meetingId,
          memberId,
          memberName: member?.name || '',
          memberRole: member?.role || '',
          status: 'unanswered',
          rsvpStatus: 'unanswered',
          actualStatus,
          actualNote: actualNote || '',
          updatedAt: nowStr,
          note: ''
        };
        return [newRecord, ...prev];
      }
    });

    await upsertActualAttendanceInFirebase(meetingId, memberId, actualStatus, actualNote);
  };

  const handleAddMeeting = async (newMeeting: Meeting): Promise<{ success: boolean; error?: string }> => {
    const res = await insertMeetingInFirebase(newMeeting);
    if (res.success) {
      const savedMeeting = res.data || newMeeting;
      setMeetings((prev) => sortMeetingsChronologically([savedMeeting, ...prev.filter((m) => m.id !== newMeeting.id)]));
      return { success: true };
    } else {
      return { success: false, error: res.error || 'שגיאה ביצירת הישיבה' };
    }
  };

  const handleUpdateMeeting = async (updatedMeeting: Meeting): Promise<{ success: boolean; error?: string }> => {
    setMeetings((prev) =>
      sortMeetingsChronologically(prev.map((m) => (m.id === updatedMeeting.id ? updatedMeeting : m)))
    );
    const res = await updateMeetingInFirebase(updatedMeeting);
    if (res && res.success === false) {
      return { success: false, error: res.error || 'שגיאה בעדכון הישיבה' };
    }
    return { success: true };
  };

  const handleDeleteMeeting = async (meetingId: string): Promise<{ success: boolean; error?: string }> => {
    const res = await deleteMeetingInFirebase(meetingId);
    if (res.success) {
      setMeetings((prev) => prev.filter((m) => m.id !== meetingId));
      return { success: true };
    } else {
      return { success: false, error: res.error || 'שגיאה במחיקת הישיבה' };
    }
  };

  const handleAddSummary = async (newSummary: PlenarySummary) => {
    const res = await insertPlenarySummaryInFirebase(newSummary);
    if (res && res.success === false) {
      throw new Error(res.error || 'נכשלה שמירת סיכום המליאה ב-Firebase');
    }
    setSummaries((prev) => [newSummary, ...prev]);
  };

  const handleUpdateSummary = async (updatedSummary: PlenarySummary) => {
    const res = await updatePlenarySummaryInFirebase(updatedSummary);
    if (res && res.success === false) {
      throw new Error(res.error || 'נכשלה עדכון סיכום המליאה ב-Firebase');
    }
    setSummaries((prev) =>
      prev.map((s) => (s.id === updatedSummary.id ? updatedSummary : s))
    );
  };

  const handleDeleteSummary = async (summaryId: string) => {
    const res = await deletePlenarySummaryInFirebase(summaryId);
    if (res && res.success === false) {
      throw new Error(res.error || 'נכשלה מחיקת סיכום המליאה ב-Firebase');
    }
    setSummaries((prev) => prev.filter((s) => s.id !== summaryId));
  };

  const handleAddMember = (newMember: CouncilMember) => {
    setCouncilMembers((prev) => {
      const existingIdx = prev.findIndex(
        (m) => m.id === newMember.id || m.email.toLowerCase() === newMember.email.toLowerCase()
      );
      if (existingIdx >= 0) {
        const copy = [...prev];
        copy[existingIdx] = newMember;
        return copy;
      }
      return [newMember, ...prev];
    });
  };

  const handleUpdateMember = async (updatedMember: CouncilMember) => {
    const res = await updateProfileInFirebase(updatedMember);
    if (res && res.success === false) {
      throw new Error(res.error || 'נכשלה שמירת השינויים בבסיס הנתונים');
    }
    setCouncilMembers((prev) =>
      prev.map((m) => (m.id === updatedMember.id ? updatedMember : m))
    );
  };

  const handleDeleteMember = async (memberId: string) => {
    const res = await deleteProfileInFirebase(memberId);
    if (res.success) {
      setCouncilMembers((prev) => prev.filter((m) => m.id !== memberId));
      return { success: true };
    } else {
      return { success: false, error: res.error || 'שגיאה במחיקת המשתמש' };
    }
  };

  const handleRefreshMembers = async () => {
    const membersData = await getProfilesFromFirebase();
    if (membersData && membersData.length > 0) {
      setCouncilMembers((prevMembers) => {
        return membersData.map((fresh) => {
          const prev = prevMembers.find((p) => p.id === fresh.id || p.name === fresh.name);
          return {
            ...fresh,
            email: fresh.email || prev?.email || ''
          };
        });
      });
    }
  };

  const handleLogin = (email: string, userProfile?: CouncilMember) => {
    const userEmail = (email || '').trim();
    const isMainAdmin = isMainAdminEmail(userEmail);

    let resolvedUser: CouncilMember;
    if (userProfile) {
      resolvedUser = {
        ...userProfile,
        email: userProfile.email || userEmail,
        isAdmin: userProfile.isAdmin || isMainAdmin
      };
    } else {
      const found = councilMembers.find((m) => m.email.toLowerCase() === userEmail.toLowerCase());
      if (found) {
        resolvedUser = {
          ...found,
          email: found.email || userEmail,
          isAdmin: found.isAdmin || isMainAdmin
        };
      } else {
        resolvedUser = {
          id: auth.currentUser?.uid || 'user-' + Date.now(),
          name: isMainAdmin ? 'מיקה אריאל מנור' : (userEmail.split('@')[0] || 'חבר/ת מועצה'),
          role: isMainAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה',
          council_position: isMainAdmin ? 'secretary_general' : '',
          faction: 'הנהלת המועצה',
          email: userEmail,
          phone: '',
          avatar: '',
          isAdmin: isMainAdmin
        };
      }
    }
    setUser(resolvedUser);
    setIsLoggedIn(true);
    setCurrentPage('dashboard');
    setAccountContext(
      userEmail || resolvedUser.id,
      resolvedUser.preferred_language,
      resolvedUser.theme_preference
    );
  };

  const handleLogout = async () => {
    if (isFirebaseConfigured) {
      try {
        await signOut(auth);
      } catch (err) {
        console.warn('Signout notice:', err);
      }
    }
    setIsLoggedIn(false);
    setUser(null);
    setCurrentPage('login');
    setAccountContext(null);
  };

  const isAgentAuthorized = canAccessSecretaryAgent(user);
  const safeCurrentPage = (currentPage === 'admin' && (!user || !user.isAdmin))
    ? 'dashboard'
    : (currentPage === 'secretary_agent' && !isAgentAuthorized)
    ? 'dashboard'
    : currentPage;

  const upcomingMeetings = React.useMemo(() => getUpcomingMeetings(meetings), [meetings]);
  const nextMeeting = upcomingMeetings[0] || null;
  const upcomingEvents = upcomingMeetings.slice(1);
  const latestSummary = summaries[0] || null;
  const userNextMeetingStatus = nextMeeting ? (userAttendanceMap[nextMeeting.id] || 'unanswered') : 'unanswered';

  const pendingCount = isAttendanceLoading
    ? 0
    : upcomingMeetings.filter((m) => {
        if (!isRsvpWindowOpen(m)) return false;
        const st = userAttendanceMap[m.id];
        return !st || st === 'unanswered';
      }).length;

  if (isAuthLoading) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center font-['Heebo','Assistant',sans-serif]" dir={language === 'en' ? 'ltr' : 'rtl'}>
        <div className="flex flex-col items-center gap-3 text-slate-500">
          <div className="w-8 h-8 border-3 border-blue-600 border-t-transparent rounded-full animate-spin" />
          <span className="text-sm font-medium">{t('status.loadingData', 'טוען נתונים...')}</span>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen w-full max-w-[100vw] overflow-x-hidden bg-slate-50 text-slate-900 font-['Heebo','Assistant',sans-serif] flex flex-col selection:bg-blue-100 selection:text-blue-900" dir={language === 'en' ? 'ltr' : 'rtl'}>
      
      {/* Top Header */}
      <Header
        currentPage={safeCurrentPage}
        onNavigate={(p) => {
          setCurrentPage(p);
          setMobileMenuOpen(false);
        }}
        currentUser={user}
        isLoggedIn={isLoggedIn}
        onLogout={handleLogout}
        onLogin={() => setCurrentPage('login')}
        notifications={notifications}
        onMarkNotificationAsRead={handleMarkNotificationAsRead}
        mobileMenuOpen={mobileMenuOpen}
        setMobileMenuOpen={setMobileMenuOpen}
        meetings={meetings}
        summaries={summaries}
        onSelectMeeting={(m) => {
          setSelectedMeetingId(m.id);
          setCurrentPage('calendar');
          setMobileMenuOpen(false);
        }}
        onSelectSummary={(s) => {
          setSelectedSummaryId(s.id);
          setCurrentPage('summaries');
          setMobileMenuOpen(false);
        }}
      />

      {/* Whole-Page Animated Container on Language Switch */}
      <AnimatePresence mode="wait">
        <motion.div
          key={`lang-shell-${language}`}
          initial={{ opacity: 0, y: 8, filter: 'blur(2px)' }}
          animate={{ opacity: 1, y: 0, filter: 'blur(0px)' }}
          exit={{ opacity: 0, y: -8, filter: 'blur(2px)' }}
          transition={{ duration: 0.24, ease: [0.16, 1, 0.3, 1] }}
          className="max-w-7xl mx-auto w-full px-3 sm:px-6 lg:px-8 flex-1 flex gap-4 sm:gap-6 mt-3 sm:mt-6 min-w-0"
        >
          {/* Navigation Sidebar */}
          {isLoggedIn && user && safeCurrentPage !== 'login' && (
            <Navigation
              currentPage={safeCurrentPage}
              onNavigate={(p) => setCurrentPage(p)}
              currentUser={user}
              pendingCount={pendingCount}
              mobileOpen={mobileMenuOpen}
              onCloseMobile={() => setMobileMenuOpen(false)}
            />
          )}

          {/* Dynamic Page View Container with Page Transition Animations */}
          <main className="flex-1 min-w-0 w-full max-w-full overflow-hidden">
            <AnimatePresence mode="wait">
              {!isLoggedIn || !user || safeCurrentPage === 'login' ? (
                <motion.div
                  key="page-login"
                  initial={{ opacity: 0, y: 14, scale: 0.99 }}
                  animate={{ opacity: 1, y: 0, scale: 1 }}
                  exit={{ opacity: 0, y: -14, scale: 0.99 }}
                  transition={{ duration: 0.25, ease: [0.16, 1, 0.3, 1] }}
                >
                  <LoginView onSuccessLogin={handleLogin} />
                </motion.div>
              ) : (
                <motion.div
                  key={`page-${safeCurrentPage}`}
                  initial={{ opacity: 0, y: 12 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -12 }}
                  transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
                  className="min-w-0 w-full"
                >
                  {safeCurrentPage === 'dashboard' && (
                    <DashboardView
                      currentUser={user}
                      nextMeeting={nextMeeting}
                      upcomingEvents={upcomingEvents}
                      userAttendanceStatus={userNextMeetingStatus}
                      onUpdateAttendance={handleUpdateAttendance}
                      latestSummary={latestSummary}
                      onNavigate={setCurrentPage}
                      attendanceRecords={attendanceRecords}
                      councilMembers={councilMembers}
                      isAttendanceLoading={isAttendanceLoading}
                    />
                  )}

                  {safeCurrentPage === 'calendar' && (
                    <CalendarView
                      meetings={meetings}
                      userAttendanceMap={userAttendanceMap}
                      onUpdateAttendance={handleUpdateAttendance}
                      currentUser={user}
                      onUpdateMeeting={handleUpdateMeeting}
                      initialSelectedMeetingId={selectedMeetingId}
                      isAttendanceLoading={isAttendanceLoading}
                    />
                  )}

                  {safeCurrentPage === 'attendance' && (
                    <AttendanceView
                      meetings={meetings}
                      meeting={nextMeeting}
                      attendanceRecords={attendanceRecords}
                      councilMembers={councilMembers}
                      userAttendanceMap={userAttendanceMap}
                      userStatus={userNextMeetingStatus}
                      onUpdateAttendance={handleUpdateAttendance}
                      onUpdateActualAttendance={handleUpdateActualAttendance}
                      isAdmin={user.isAdmin}
                      currentUser={user}
                      isAttendanceLoading={isAttendanceLoading}
                    />
                  )}

                  {safeCurrentPage === 'summaries' && (
                    <PlenarySummariesView
                      summaries={summaries}
                      currentUser={user}
                      councilMembers={councilMembers}
                      onUpdateSummary={handleUpdateSummary}
                      onDeleteSummary={handleDeleteSummary}
                      initialSelectedSummaryId={selectedSummaryId}
                    />
                  )}

                  {safeCurrentPage === 'admin' && user.isAdmin && (
                    <AdminView
                      councilMembers={councilMembers}
                      meetings={meetings}
                      attendanceRecords={attendanceRecords}
                      summaries={summaries}
                      onAddMeeting={handleAddMeeting}
                      onAddSummary={handleAddSummary}
                      onAddMember={handleAddMember}
                      onRefreshMembers={handleRefreshMembers}
                      onUpdateMeeting={handleUpdateMeeting}
                      onDeleteMeeting={handleDeleteMeeting}
                      onUpdateSummary={handleUpdateSummary}
                      onDeleteSummary={handleDeleteSummary}
                      onUpdateMember={handleUpdateMember}
                      onDeleteMember={handleDeleteMember}
                    />
                  )}

                  {safeCurrentPage === 'secretary_agent' && isAgentAuthorized && (
                    <SecretaryAgentView
                      currentUser={user}
                      onNavigateBack={() => setCurrentPage('dashboard')}
                      meetings={meetings}
                      attendanceRecords={attendanceRecords}
                      councilMembers={councilMembers}
                      isAttendanceLoading={isAttendanceLoading}
                    />
                  )}

                  {safeCurrentPage === 'settings' && (
                    <SettingsView
                      currentUser={user}
                      onUpdateUserPreferences={(updates) => {
                        setUser((prev) => (prev ? { ...prev, ...updates } : prev));
                      }}
                    />
                  )}
                </motion.div>
              )}
            </AnimatePresence>
          </main>
        </motion.div>
      </AnimatePresence>

    </div>
  );
}
