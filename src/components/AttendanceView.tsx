import React, { useState } from 'react';
import { Meeting, AttendanceRecord, AttendanceStatus, ActualAttendanceStatus, CouncilMember } from '../types';
import { useLanguage } from '../i18n/LanguageContext';
import { formatCouncilPosition } from '../i18n/translations';
import { getMeetingsInRsvpWindow, isRsvpWindowOpen, isMoreThan7DaysAway, getUpcomingMeetings } from '../lib/meetingUtils';
import { UserAvatar } from './UserAvatar';
import { 
  CheckSquare, 
  CheckCircle2, 
  XCircle, 
  Clock, 
  Users, 
  UserCheck, 
  UserX, 
  Search, 
  Filter, 
  Printer, 
  AlertCircle, 
  Send, 
  MessageSquare, 
  ShieldCheck, 
  Calendar,
  Info,
  ChevronDown,
  Save,
  Check,
  MapPin,
  ClipboardList
} from 'lucide-react';

interface AttendanceViewProps {
  meetings?: Meeting[];
  meeting?: Meeting | null;
  attendanceRecords: AttendanceRecord[];
  councilMembers: CouncilMember[];
  userAttendanceMap?: Record<string, AttendanceStatus>;
  userStatus?: AttendanceStatus;
  onUpdateAttendance: (meetingId: string, status: AttendanceStatus, note?: string) => void;
  onUpdateActualAttendance?: (meetingId: string, memberId: string, actualStatus: ActualAttendanceStatus, actualNote?: string) => Promise<void> | void;
  isAdmin?: boolean;
  currentUser?: CouncilMember;
  isAttendanceLoading?: boolean;
}

export const AttendanceView: React.FC<AttendanceViewProps> = ({
  meetings = [],
  meeting = null,
  attendanceRecords,
  councilMembers,
  userAttendanceMap = {},
  userStatus = 'unanswered',
  onUpdateAttendance,
  onUpdateActualAttendance,
  isAdmin = false,
  currentUser,
  isAttendanceLoading = false
}) => {
  const { t } = useLanguage();

  // Combine meetings list (fallback to single meeting prop if meetings array is empty)
  const allMeetings = React.useMemo(() => {
    if (meetings && meetings.length > 0) return meetings;
    if (meeting) return [meeting];
    return [];
  }, [meetings, meeting]);

  // Determine meetings within the 7-day RSVP window
  const meetingsInWindow = React.useMemo(() => {
    return getMeetingsInRsvpWindow(allMeetings);
  }, [allMeetings]);

  // Meetings that are more than 7 days away
  const futureMeetings = React.useMemo(() => {
    return getUpcomingMeetings(allMeetings).filter((m) => isMoreThan7DaysAway(m));
  }, [allMeetings]);

  // Selected meeting for Admin overview & actual attendance management
  const [selectedAdminMeetingId, setSelectedAdminMeetingId] = useState<string>(() => {
    if (meetingsInWindow.length > 0) return meetingsInWindow[0].id;
    if (allMeetings.length > 0) return allMeetings[0].id;
    return '';
  });

  // Ensure selectedAdminMeetingId is valid if meetings change
  React.useEffect(() => {
    if (allMeetings.length > 0 && (!selectedAdminMeetingId || !allMeetings.some(m => m.id === selectedAdminMeetingId))) {
      setSelectedAdminMeetingId(meetingsInWindow.length > 0 ? meetingsInWindow[0].id : allMeetings[0].id);
    }
  }, [allMeetings, meetingsInWindow, selectedAdminMeetingId]);

  const activeAdminMeeting = allMeetings.find((m) => m.id === selectedAdminMeetingId) || allMeetings[0] || null;

  // Local state for RSVP forms per meeting (keyed by meetingId)
  const [rsvpForms, setRsvpForms] = useState<Record<string, { status: AttendanceStatus; note: string; submitted: boolean }>>({});

  // Initialize RSVP form state for meetings in window
  React.useEffect(() => {
    if (!currentUser) return;
    const initial: Record<string, { status: AttendanceStatus; note: string; submitted: boolean }> = {};
    meetingsInWindow.forEach((m) => {
      const rec = attendanceRecords.find((r) => r.meetingId === m.id && r.memberId === currentUser.id);
      const currentRsvp = rec?.rsvpStatus || rec?.status || userAttendanceMap[m.id] || 'unanswered';
      initial[m.id] = {
        status: currentRsvp === 'attending' ? 'attending' : currentRsvp === 'not_attending' ? 'not_attending' : 'attending',
        note: rec?.note || '',
        submitted: false
      };
    });
    setRsvpForms((prev) => ({ ...initial, ...prev }));
  }, [meetingsInWindow, attendanceRecords, currentUser, userAttendanceMap]);

  // Admin table filters & search
  const [filterCategory, setFilterCategory] = useState<'all' | 'attending' | 'not_attending' | 'unanswered'>('all');
  const [searchQuery, setSearchQuery] = useState('');

  // Local state for Admin actual attendance edits (memberId -> { actualStatus, actualNote, saved })
  const [adminEdits, setAdminEdits] = useState<Record<string, { actualStatus: ActualAttendanceStatus | ''; actualNote: string; saved: boolean; saving: boolean }>>({});

  // Sync admin edits when activeAdminMeeting changes
  React.useEffect(() => {
    if (!activeAdminMeeting) return;
    const initial: Record<string, { actualStatus: ActualAttendanceStatus | ''; actualNote: string; saved: boolean; saving: boolean }> = {};
    councilMembers.forEach((m) => {
      const rec = attendanceRecords.find((r) => r.meetingId === activeAdminMeeting.id && r.memberId === m.id);
      initial[m.id] = {
        actualStatus: rec?.actualStatus || '',
        actualNote: rec?.actualNote || '',
        saved: false,
        saving: false
      };
    });
    setAdminEdits(initial);
  }, [activeAdminMeeting?.id, attendanceRecords, councilMembers]);

  // Handler for Member RSVP submission
  const handleMemberSubmit = (meetingId: string, e: React.FormEvent) => {
    e.preventDefault();
    const formData = rsvpForms[meetingId];
    if (!formData) return;
    onUpdateAttendance(meetingId, formData.status, formData.note);
    setRsvpForms((prev) => ({
      ...prev,
      [meetingId]: { ...prev[meetingId], submitted: true }
    }));
    setTimeout(() => {
      setRsvpForms((prev) => {
        if (!prev[meetingId]) return prev;
        return { ...prev, [meetingId]: { ...prev[meetingId], submitted: false } };
      });
    }, 3000);
  };

  // Handler for Admin updating actual attendance outcome
  const handleSaveActualAttendance = async (memberId: string, targetStatus?: ActualAttendanceStatus) => {
    if (!activeAdminMeeting || !onUpdateActualAttendance) return;
    const currentEdit = adminEdits[memberId];
    const statusToSave = targetStatus !== undefined ? targetStatus : (currentEdit?.actualStatus as ActualAttendanceStatus);
    if (!statusToSave) return;

    setAdminEdits((prev) => ({
      ...prev,
      [memberId]: { ...prev[memberId], saving: true, actualStatus: statusToSave }
    }));

    try {
      await onUpdateActualAttendance(activeAdminMeeting.id, memberId, statusToSave, currentEdit?.actualNote);
      setAdminEdits((prev) => ({
        ...prev,
        [memberId]: { ...prev[memberId], saving: false, saved: true, actualStatus: statusToSave }
      }));
      setTimeout(() => {
        setAdminEdits((prev) => {
          if (!prev[memberId]) return prev;
          return { ...prev, [memberId]: { ...prev[memberId], saved: false } };
        });
      }, 2500);
    } catch (err) {
      console.error('Error updating actual attendance:', err);
      setAdminEdits((prev) => ({
        ...prev,
        [memberId]: { ...prev[memberId], saving: false }
      }));
    }
  };

  // Construct effective attendance records for activeAdminMeeting
  const activeMeetingRecords = React.useMemo(() => {
    if (!activeAdminMeeting) return [];
    const recordMap = new Map<string, AttendanceRecord>();
    attendanceRecords.forEach((r) => {
      if (r.meetingId === activeAdminMeeting.id && r.memberId) {
        recordMap.set(r.memberId, r);
      }
    });

    return councilMembers.map((m) => {
      const existing = recordMap.get(m.id);
      if (existing) {
        return {
          ...existing,
          memberName: m.name || existing.memberName || 'חבר/ת מועצה',
          memberRole: m.role || existing.memberRole || 'חבר/ת מועצה'
        };
      }
      return {
        meetingId: activeAdminMeeting.id,
        memberId: m.id,
        memberName: m.name,
        memberRole: m.role || 'חבר/ת מועצה',
        status: 'unanswered' as AttendanceStatus,
        rsvpStatus: 'unanswered' as AttendanceStatus,
        updatedAt: '-',
        note: ''
      };
    });
  }, [activeAdminMeeting, attendanceRecords, councilMembers]);

  // Statistics for activeAdminMeeting
  const attendingCount = activeMeetingRecords.filter((r) => r.rsvpStatus === 'attending' || r.status === 'attending').length;
  const notAttendingCount = activeMeetingRecords.filter((r) => r.rsvpStatus === 'not_attending' || r.status === 'not_attending').length;
  const unansweredCount = activeMeetingRecords.filter((r) => !r.rsvpStatus || r.rsvpStatus === 'unanswered' || r.status === 'unanswered').length;
  const totalCount = activeMeetingRecords.length;
  const attendingPercent = totalCount > 0 ? Math.round((attendingCount / totalCount) * 100) : 0;

  // Actual attendance counts for Admin
  const actualAttendedCount = activeMeetingRecords.filter((r) => r.actualStatus === 'attended' || r.actualStatus === 'attended_last_minute').length;

  // Filtered records for Admin Table
  const filteredRecords = activeMeetingRecords.filter((rec) => {
    const effectiveRsvp = rec.rsvpStatus || rec.status || 'unanswered';
    const matchesFilter = 
      filterCategory === 'all' || 
      (filterCategory === 'attending' && effectiveRsvp === 'attending') ||
      (filterCategory === 'not_attending' && effectiveRsvp === 'not_attending') ||
      (filterCategory === 'unanswered' && effectiveRsvp === 'unanswered');

    const memberInfo = councilMembers.find((m) => m.id === rec.memberId);
    const searchTarget = `${memberInfo?.name || rec.memberName || ''} ${memberInfo?.role || ''} ${memberInfo?.faction || ''}`.toLowerCase();
    const matchesSearch = !searchQuery || searchTarget.includes(searchQuery.toLowerCase());

    return matchesFilter && matchesSearch;
  });

  const getCategoryLabel = (category: string) => {
    switch (category) {
      case 'מליאה': return t('category.plenary');
      case 'ועדת חינוך': return t('category.education');
      case 'ועדת תכנון ובנייה': return t('category.planning');
      case 'ועדת כספים': return t('category.finance');
      case 'אירוע עירוני': return t('category.cityEvent');
      default: return category;
    }
  };

  const getActualOutcomeLabel = (status: ActualAttendanceStatus | string) => {
    switch (status) {
      case 'attended': return t('actualAttendance.attended');
      case 'canceled_last_minute': return t('actualAttendance.canceledLastMinute');
      case 'attended_last_minute': return t('actualAttendance.attendedLastMinute');
      case 'approved_absence': return t('actualAttendance.approvedAbsence');
      case 'unexcused_absence': return t('actualAttendance.unexcusedAbsence');
      default: return t('actualAttendance.selectOutcomePrompt');
    }
  };

  return (
    <div className="space-y-8 pb-12" dir="rtl">
      
      {/* 1. Page Title Header */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-5 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <div className="p-2 bg-emerald-50 text-emerald-700 rounded-xl">
              <CheckSquare className="w-5 h-5" />
            </div>
            <h1 className="text-xl sm:text-2xl font-extrabold text-slate-900 tracking-tight">
              {t('attendance.pageTitle')}
            </h1>
          </div>
          <p className="text-xs text-slate-500 mt-1">
            {isAdmin
              ? t('attendance.subtitleAdmin')
              : t('attendance.subtitleMember')}
          </p>
        </div>

        {isAdmin && (
          <button 
            onClick={() => window.print()} 
            className="self-start sm:self-auto flex items-center gap-2 px-3.5 py-2 bg-slate-100 hover:bg-slate-200 text-slate-800 text-xs font-bold rounded-xl transition-colors border border-slate-200 cursor-pointer"
          >
            <Printer className="w-4 h-4 text-slate-600" />
            <span>{t('attendance.printReport')}</span>
          </button>
        )}
      </div>

      {/* 2. MEMBER RSVP SECTION: Events within the 7-day RSVP window */}
      <div className="space-y-5">
        <div className="flex items-center justify-between">
          <h2 className="font-extrabold text-base sm:text-lg text-slate-900 flex items-center gap-2">
            <Calendar className="w-5 h-5 text-blue-700" />
            <span>{t('attendance.activeEventsInWindow')}</span>
          </h2>
          {meetingsInWindow.length > 0 && (
            <span className="text-xs font-bold bg-blue-50 text-blue-800 px-3 py-1 rounded-full border border-blue-200">
              {meetingsInWindow.length} {meetingsInWindow.length === 1 ? t('attendance.singleMeetingOpen') : t('attendance.multipleMeetingsOpen')}
            </span>
          )}
        </div>

        {meetingsInWindow.length === 0 ? (
          <div className="bg-white rounded-3xl border border-slate-200/80 p-8 text-center shadow-xs space-y-3">
            <Calendar className="w-10 h-10 mx-auto text-slate-400" />
            <h3 className="text-base font-bold text-slate-800">{t('attendance.noActiveRsvpMeetings')}</h3>
            <p className="text-xs text-slate-500 max-w-md mx-auto leading-relaxed">
              {t('attendance.rsvpWindowNotice')}
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-6">
            {meetingsInWindow.map((currentMeeting) => {
              const currentForm = rsvpForms[currentMeeting.id] || { status: 'attending', note: '', submitted: false };
              const memberRec = attendanceRecords.find((r) => r.meetingId === currentMeeting.id && r.memberId === currentUser?.id);
              const currentStatus = memberRec?.rsvpStatus || memberRec?.status || userAttendanceMap[currentMeeting.id] || 'unanswered';

              return (
                <div 
                  key={currentMeeting.id} 
                  id={`rsvp-card-${currentMeeting.id}`}
                  className="bg-gradient-to-br from-slate-900 via-slate-800 to-blue-950 rounded-3xl p-6 sm:p-8 text-white shadow-xl space-y-6"
                >
                  {/* Meeting Header */}
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-700/80 pb-5">
                    <div>
                      <div className="flex items-center gap-2 mb-2">
                        <span className="text-xs font-bold text-blue-300 bg-blue-900/60 px-3 py-1 rounded-full border border-blue-500/30 inline-block">
                          {getCategoryLabel(currentMeeting.category)}
                        </span>
                        <span className="text-[11px] font-bold text-amber-300 bg-amber-950/60 px-2.5 py-0.5 rounded-full border border-amber-500/30">
                          {t('attendance.rsvpOpenBadge')}
                        </span>
                      </div>
                      <h3 className="text-xl sm:text-2xl font-black text-white">
                        {currentMeeting.title}
                      </h3>
                      <div className="flex flex-wrap items-center gap-3 text-xs text-slate-300 mt-2">
                        <span className="flex items-center gap-1">
                          <Calendar className="w-3.5 h-3.5 text-blue-400" />
                          {currentMeeting.date}
                        </span>
                        <span className="flex items-center gap-1">
                          <Clock className="w-3.5 h-3.5 text-blue-400" />
                          {currentMeeting.time}
                        </span>
                        <span className="flex items-center gap-1">
                          <MapPin className="w-3.5 h-3.5 text-blue-400" />
                          {currentMeeting.location}
                        </span>
                      </div>
                    </div>

                    {/* Current User Status Indicator */}
                    <div className="text-right bg-slate-800/80 p-3.5 rounded-2xl border border-slate-700 space-y-1 sm:min-w-[160px]">
                      <span className="text-[11px] text-slate-400 block font-semibold">{t('attendance.yourStatus')}</span>
                      {currentStatus === 'attending' && (
                        <span className="inline-flex items-center gap-1 text-xs font-bold text-emerald-400 bg-emerald-950/80 px-2.5 py-1 rounded-full border border-emerald-500/40">
                          <CheckCircle2 className="w-3.5 h-3.5" /> {t('attendance.attending')}
                        </span>
                      )}
                      {currentStatus === 'not_attending' && (
                        <span className="inline-flex items-center gap-1 text-xs font-bold text-rose-400 bg-rose-950/80 px-2.5 py-1 rounded-full border border-rose-500/40">
                          <XCircle className="w-3.5 h-3.5" /> {t('attendance.notAttending')}
                        </span>
                      )}
                      {(!currentStatus || currentStatus === 'unanswered') && (
                        <span className="inline-flex items-center gap-1 text-xs font-bold text-slate-300 bg-slate-700/80 px-2.5 py-1 rounded-full border border-slate-600">
                          {t('attendance.unanswered')}
                        </span>
                      )}
                    </div>
                  </div>

                  {/* RSVP Form */}
                  {isAttendanceLoading ? (
                    <div className="p-8 text-center flex flex-col items-center justify-center gap-3 bg-slate-800/50 rounded-2xl border border-slate-700/60">
                      <div className="w-6 h-6 border-2 border-blue-400 border-t-transparent rounded-full animate-spin" />
                      <span className="text-xs text-slate-300 font-medium">{t('attendance.loadingSupabase')}</span>
                    </div>
                  ) : (
                    <form onSubmit={(e) => handleMemberSubmit(currentMeeting.id, e)} className="space-y-5">
                      <div className="space-y-2">
                        <label className="text-xs font-bold text-slate-200 block">
                          {t('attendance.chooseStatusPrompt')}
                        </label>
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                          
                          {/* Option 1: Attending */}
                          <button
                            type="button"
                            id={`btn-attending-${currentMeeting.id}`}
                            onClick={() => setRsvpForms(prev => ({
                              ...prev,
                              [currentMeeting.id]: { ...prev[currentMeeting.id], status: 'attending' }
                            }))}
                            className={`p-4 rounded-2xl border-2 text-right transition-all flex items-center justify-between cursor-pointer ${
                              currentForm.status === 'attending'
                                ? 'bg-emerald-600 text-white border-emerald-400 shadow-lg scale-[1.01]'
                                : 'bg-slate-800/80 hover:bg-slate-800 text-slate-200 border-slate-700'
                            }`}
                          >
                            <div className="flex items-center gap-3">
                              <CheckCircle2 className={`w-6 h-6 ${currentForm.status === 'attending' ? 'text-white' : 'text-emerald-400'}`} />
                              <div>
                                <span className="font-extrabold text-sm block">{t('attendance.attending')}</span>
                                <span className="text-[11px] opacity-80 font-normal">{t('attendance.attendingFull')}</span>
                              </div>
                            </div>
                          </button>

                          {/* Option 2: Not Attending */}
                          <button
                            type="button"
                            id={`btn-not-attending-${currentMeeting.id}`}
                            onClick={() => setRsvpForms(prev => ({
                              ...prev,
                              [currentMeeting.id]: { ...prev[currentMeeting.id], status: 'not_attending' }
                            }))}
                            className={`p-4 rounded-2xl border-2 text-right transition-all flex items-center justify-between cursor-pointer ${
                              currentForm.status === 'not_attending'
                                ? 'bg-rose-600 text-white border-rose-400 shadow-lg scale-[1.01]'
                                : 'bg-slate-800/80 hover:bg-slate-800 text-slate-200 border-slate-700'
                            }`}
                          >
                            <div className="flex items-center gap-3">
                              <XCircle className={`w-6 h-6 ${currentForm.status === 'not_attending' ? 'text-white' : 'text-rose-400'}`} />
                              <div>
                                <span className="font-extrabold text-sm block">{t('attendance.notAttending')}</span>
                                <span className="text-[11px] opacity-80 font-normal">{t('attendance.notAttendingNotice')}</span>
                              </div>
                            </div>
                          </button>

                        </div>
                      </div>

                      {/* Optional Note */}
                      <div className="space-y-1.5">
                        <label className="text-xs font-bold text-slate-300 flex items-center gap-1.5">
                          <MessageSquare className="w-4 h-4 text-blue-400" />
                          {t('attendance.noteLabel')}
                        </label>
                        <input
                          type="text"
                          value={currentForm.note}
                          onChange={(e) => {
                            const val = e.target.value;
                            setRsvpForms(prev => ({
                              ...prev,
                              [currentMeeting.id]: { ...prev[currentMeeting.id], note: val }
                            }));
                          }}
                          placeholder={t('attendance.notePlaceholder')}
                          className="w-full p-3 bg-slate-800/90 border border-slate-700 rounded-xl text-xs text-white placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
                        />
                      </div>

                      {/* Submit Button & Feedback */}
                      <div className="flex items-center justify-between pt-2">
                        <button
                          type="submit"
                          id={`submit-rsvp-${currentMeeting.id}`}
                          className="px-6 py-2.5 bg-blue-600 hover:bg-blue-500 text-white font-bold text-xs rounded-xl shadow-md transition-all flex items-center gap-2 cursor-pointer"
                        >
                          <Send className="w-4 h-4" />
                          <span>{t('attendance.submitButton')}</span>
                        </button>

                        {currentForm.submitted && (
                          <span className="text-xs font-bold text-emerald-400 bg-emerald-950/80 border border-emerald-500/50 px-3 py-1.5 rounded-xl animate-bounce flex items-center gap-1.5">
                            <Check className="w-4 h-4" />
                            {t('attendance.successMessage')}
                          </span>
                        )}
                      </div>
                    </form>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* 3. FUTURE EVENTS SECTION (>7 Days Away): Admin planning/monitoring only, strictly hidden for regular members */}
      {isAdmin && futureMeetings.length > 0 && (
        <div className="bg-slate-50 rounded-2xl border border-slate-200/80 p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h3 className="font-extrabold text-sm text-slate-800 flex items-center gap-2">
              <Clock className="w-4 h-4 text-slate-500" />
              <span>{t('attendance.futureEventsTitle')}</span>
            </h3>
            <span className="text-xs text-slate-500 font-medium">
              {t('attendance.futureEventsDesc')}
            </span>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {futureMeetings.map((fm) => (
              <div key={fm.id} className="bg-white rounded-xl border border-slate-200/90 p-4 space-y-2.5">
                <div className="flex items-center justify-between">
                  <span className="text-[11px] font-bold text-blue-700 bg-blue-50 px-2.5 py-0.5 rounded-full border border-blue-200">
                    {getCategoryLabel(fm.category)}
                  </span>
                  <span className="text-[10px] text-amber-700 font-bold bg-amber-50 px-2 py-0.5 rounded-md border border-amber-200">
                    {t('attendance.moreThan7Days')}
                  </span>
                </div>
                <h4 className="font-bold text-xs text-slate-900 leading-snug">{fm.title}</h4>
                <div className="text-[11px] text-slate-500 space-y-1">
                  <div>📅 {fm.date} ({fm.time})</div>
                  <div>📍 {fm.location}</div>
                </div>
                <div className="pt-2 border-t border-slate-100 flex items-center gap-1.5 text-[11px] text-slate-600">
                  <Info className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                  <span>{t('attendance.rsvpWindowNotice')}</span>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* 4. ADMIN & SECRETARY SECTION: Management, RSVP overview, and Actual Attendance Recording */}
      {isAdmin && activeAdminMeeting && (
        <div className="space-y-6 pt-4 border-t border-slate-200">
          
          {/* Admin Section Header & Meeting Selector */}
          <div className="bg-white rounded-2xl border border-slate-200/80 p-5 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
            <div>
              <div className="flex items-center gap-2">
                <div className="p-2 bg-purple-50 text-purple-700 rounded-xl">
                  <ClipboardList className="w-5 h-5" />
                </div>
                <h2 className="text-lg font-extrabold text-slate-900">
                  {t('attendance.adminOverviewTitle')}
                </h2>
              </div>
              <p className="text-xs text-slate-500 mt-1">
                {t('actualAttendance.adminSectionDesc')}
              </p>
            </div>

            {/* Meeting Selector dropdown */}
            <div className="flex items-center gap-2">
              <label className="text-xs font-bold text-slate-700 whitespace-nowrap">
                {t('attendance.selectMeetingLabel')}
              </label>
              <select
                value={selectedAdminMeetingId}
                onChange={(e) => setSelectedAdminMeetingId(e.target.value)}
                className="text-xs font-bold bg-slate-50 border border-slate-300 rounded-xl px-3 py-2 text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-600 cursor-pointer max-w-xs truncate"
              >
                {allMeetings.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.title} ({m.date})
                  </option>
                ))}
              </select>
            </div>
          </div>

          {/* Metric Cards (RSVP status & Actual Attendance status) */}
          <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
            
            {/* מגיעים בהצהרה */}
            <div className="bg-white rounded-2xl border border-emerald-200/80 p-5 shadow-xs space-y-1.5 relative overflow-hidden">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-emerald-800 uppercase tracking-wider">{t('attendance.statAttendingTitle')}</span>
                <div className="p-2 bg-emerald-100 text-emerald-700 rounded-xl">
                  <UserCheck className="w-4 h-4" />
                </div>
              </div>
              <div className="flex items-baseline gap-2">
                <span className="text-2xl font-black text-emerald-950">{attendingCount}</span>
                <span className="text-xs text-emerald-700 font-bold">({attendingPercent}%)</span>
              </div>
              <p className="text-[11px] text-slate-500">{t('attendance.statAttendingDesc')}</p>
              <div className="absolute bottom-0 left-0 right-0 h-1.5 bg-emerald-500" />
            </div>

            {/* לא מגיעים בהצהרה */}
            <div className="bg-white rounded-2xl border border-rose-200/80 p-5 shadow-xs space-y-1.5 relative overflow-hidden">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-rose-800 uppercase tracking-wider">{t('attendance.statNotAttendingTitle')}</span>
                <div className="p-2 bg-rose-100 text-rose-700 rounded-xl">
                  <UserX className="w-4 h-4" />
                </div>
              </div>
              <div className="flex items-baseline gap-2">
                <span className="text-2xl font-black text-rose-950">{notAttendingCount}</span>
                <span className="text-xs text-rose-700 font-bold">{t('attendance.membersUnit')}</span>
              </div>
              <p className="text-[11px] text-slate-500">{t('attendance.statNotAttendingDesc')}</p>
              <div className="absolute bottom-0 left-0 right-0 h-1.5 bg-rose-500" />
            </div>

            {/* טרם השיבו */}
            <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs space-y-1.5 relative overflow-hidden">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-slate-700 uppercase tracking-wider">{t('attendance.filterPending')}</span>
                <div className="p-2 bg-slate-100 text-slate-700 rounded-xl">
                  <Clock className="w-4 h-4" />
                </div>
              </div>
              <div className="flex items-baseline gap-2">
                <span className="text-2xl font-black text-slate-900">{unansweredCount}</span>
                <span className="text-xs text-slate-600 font-bold">{t('attendance.membersUnit')}</span>
              </div>
              <p className="text-[11px] text-slate-500">{t('attendance.statPendingDesc')}</p>
              <div className="absolute bottom-0 left-0 right-0 h-1.5 bg-slate-400" />
            </div>

            {/* נוכחות בפועל שנרשמה */}
            <div className="bg-white rounded-2xl border border-indigo-200/80 p-5 shadow-xs space-y-1.5 relative overflow-hidden">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-indigo-800 uppercase tracking-wider">{t('actualAttendance.title')}</span>
                <div className="p-2 bg-indigo-100 text-indigo-700 rounded-xl">
                  <ShieldCheck className="w-4 h-4" />
                </div>
              </div>
              <div className="flex items-baseline gap-2">
                <span className="text-2xl font-black text-indigo-950">{actualAttendedCount}</span>
                <span className="text-xs text-indigo-700 font-bold">{t('actualAttendance.actuallyAttendedBadge')}</span>
              </div>
              <p className="text-[11px] text-slate-500">{t('actualAttendance.outOfMembers').replace('{total}', String(totalCount))}</p>
              <div className="absolute bottom-0 left-0 right-0 h-1.5 bg-indigo-600" />
            </div>

          </div>

          {/* Detailed Council Members Attendance & Actual Attendance Management Table */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden space-y-4 p-5">
            
            {/* Table Header: Filters & Search */}
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div className="relative max-w-xs w-full">
                <Search className="w-4 h-4 text-slate-400 absolute right-3 top-2.5 pointer-events-none" />
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder={t('attendance.searchPlaceholder')}
                  className="w-full pr-9 pl-3 py-2 text-xs bg-slate-50 border border-slate-200 rounded-xl focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
              </div>

              {/* Status filter chips */}
              <div className="flex items-center gap-1.5 overflow-x-auto pb-1 scrollbar-none">
                <button
                  onClick={() => setFilterCategory('all')}
                  className={`px-3 py-1.5 rounded-xl text-xs font-bold transition-all cursor-pointer ${
                    filterCategory === 'all'
                      ? 'bg-slate-900 text-white'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                  }`}
                >
                  {t('attendance.filterAll')} ({totalCount})
                </button>
                <button
                  onClick={() => setFilterCategory('attending')}
                  className={`px-3 py-1.5 rounded-xl text-xs font-bold transition-all cursor-pointer ${
                    filterCategory === 'attending'
                      ? 'bg-emerald-700 text-white'
                      : 'bg-emerald-50 text-emerald-800 hover:bg-emerald-100'
                  }`}
                >
                  {t('attendance.filterAttending')} ({attendingCount})
                </button>
                <button
                  onClick={() => setFilterCategory('not_attending')}
                  className={`px-3 py-1.5 rounded-xl text-xs font-bold transition-all cursor-pointer ${
                    filterCategory === 'not_attending'
                      ? 'bg-rose-700 text-white'
                      : 'bg-rose-50 text-rose-800 hover:bg-rose-100'
                  }`}
                >
                  {t('attendance.filterNotAttending')} ({notAttendingCount})
                </button>
                <button
                  onClick={() => setFilterCategory('unanswered')}
                  className={`px-3 py-1.5 rounded-xl text-xs font-bold transition-all cursor-pointer ${
                    filterCategory === 'unanswered'
                      ? 'bg-slate-700 text-white'
                      : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
                  }`}
                >
                  {t('attendance.filterPending')} ({unansweredCount})
                </button>
              </div>
            </div>

            {/* Table Content */}
            <div className="overflow-x-auto border border-slate-200 rounded-2xl">
              <table className="w-full text-right text-xs">
                <thead className="bg-slate-50 text-slate-700 font-bold border-b border-slate-200">
                  <tr>
                    <th className="p-3.5">{t('attendance.thMember')}</th>
                    <th className="p-3.5">{t('attendance.thRoleFaction')}</th>
                    <th className="p-3.5">{t('actualAttendance.thRsvpStatus')}</th>
                    <th className="p-3.5 min-w-[220px]">{t('actualAttendance.thActualStatus')}</th>
                    <th className="p-3.5 min-w-[180px]">{t('actualAttendance.thActualNote')}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 text-slate-800">
                  {filteredRecords.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="p-8 text-center text-slate-400">
                        {t('attendance.noMatchingRecords')}
                      </td>
                    </tr>
                  ) : (
                    filteredRecords.map((rec) => {
                      const memberInfo = councilMembers.find((m) => m.id === rec.memberId);
                      const currentEdit = adminEdits[rec.memberId] || {
                        actualStatus: rec.actualStatus || '',
                        actualNote: rec.actualNote || '',
                        saved: false,
                        saving: false
                      };
                      const effectiveRsvp = rec.rsvpStatus || rec.status || 'unanswered';

                      return (
                        <tr key={rec.memberId} className="hover:bg-slate-50/80 transition-colors">
                          
                          {/* Member Name & Avatar */}
                          <td className="p-3.5">
                            <div className="flex items-center gap-3">
                              <UserAvatar
                                name={memberInfo?.name || rec.memberName || t('attendance.defaultMemberRole')}
                                avatarUrl={memberInfo?.avatar}
                                size="sm"
                                className="ring-1 ring-slate-200"
                              />
                              <div>
                                <span className="font-bold text-slate-900 block">
                                  {memberInfo?.name || rec.memberName || t('attendance.defaultMemberRole')}
                                </span>
                                {memberInfo?.faction && (
                                  <span className="text-[11px] text-slate-500 block">
                                    {memberInfo.faction}
                                  </span>
                                )}
                              </div>
                            </div>
                          </td>

                          {/* Council Position */}
                          <td className="p-3.5">
                            <span className="font-semibold block text-slate-800">
                              {formatCouncilPosition(memberInfo?.council_position, memberInfo?.custom_position, t) || (
                                <span className="text-slate-400 font-normal">—</span>
                              )}
                            </span>
                          </td>

                          {/* RSVP Declaration */}
                          <td className="p-3.5">
                            <div className="space-y-1">
                              {effectiveRsvp === 'attending' && (
                                <span className="inline-flex items-center gap-1 font-bold text-emerald-800 bg-emerald-100 px-2.5 py-1 rounded-full border border-emerald-200">
                                  <CheckCircle2 className="w-3.5 h-3.5" /> {t('attendance.attending')}
                                </span>
                              )}
                              {effectiveRsvp === 'not_attending' && (
                                <span className="inline-flex items-center gap-1 font-bold text-rose-800 bg-rose-100 px-2.5 py-1 rounded-full border border-rose-200">
                                  <XCircle className="w-3.5 h-3.5" /> {t('attendance.notAttending')}
                                </span>
                              )}
                              {effectiveRsvp === 'unanswered' && (
                                <span className="inline-flex items-center gap-1 font-bold text-slate-600 bg-slate-100 px-2.5 py-1 rounded-full border border-slate-200">
                                  <Clock className="w-3.5 h-3.5" /> {t('attendance.unanswered')}
                                </span>
                              )}
                              {rec.note && (
                                <span className="text-[10px] text-slate-500 block truncate max-w-[140px]" title={rec.note}>
                                  💬 {rec.note}
                                </span>
                              )}
                            </div>
                          </td>

                          {/* Actual Attendance Outcome Selector (Admin Only) */}
                          <td className="p-3.5">
                            <div className="space-y-1.5">
                              <select
                                value={currentEdit.actualStatus}
                                onChange={(e) => {
                                  const val = e.target.value as ActualAttendanceStatus;
                                  setAdminEdits(prev => ({
                                    ...prev,
                                    [rec.memberId]: { ...prev[rec.memberId], actualStatus: val }
                                  }));
                                  if (val) {
                                    handleSaveActualAttendance(rec.memberId, val);
                                  }
                                }}
                                className="w-full text-xs font-semibold bg-white border border-slate-300 rounded-xl px-2.5 py-1.5 text-slate-900 focus:ring-2 focus:ring-purple-600 focus:outline-none cursor-pointer"
                              >
                                <option value="">— {t('actualAttendance.selectOutcomePrompt')} —</option>
                                <option value="attended">1. {t('actualAttendance.attended')}</option>
                                <option value="canceled_last_minute">2. {t('actualAttendance.canceledLastMinute')}</option>
                                <option value="attended_last_minute">3. {t('actualAttendance.attendedLastMinute')}</option>
                                <option value="approved_absence">4. {t('actualAttendance.approvedAbsence')}</option>
                                <option value="unexcused_absence">5. {t('actualAttendance.unexcusedAbsence')}</option>
                              </select>

                              {currentEdit.saved && (
                                <span className="text-[10px] font-bold text-emerald-600 flex items-center gap-1">
                                  <Check className="w-3 h-3" /> {t('actualAttendance.savedSuccess')}
                                </span>
                              )}
                            </div>
                          </td>

                          {/* Actual Note / Reason & Save Button */}
                          <td className="p-3.5">
                            <div className="flex items-center gap-2">
                              <input
                                type="text"
                                value={currentEdit.actualNote}
                                onChange={(e) => {
                                  const val = e.target.value;
                                  setAdminEdits(prev => ({
                                    ...prev,
                                    [rec.memberId]: { ...prev[rec.memberId], actualNote: val }
                                  }));
                                }}
                                onBlur={() => {
                                  if (currentEdit.actualStatus) {
                                    handleSaveActualAttendance(rec.memberId);
                                  }
                                }}
                                placeholder={t('actualAttendance.notePlaceholder')}
                                className="w-full p-1.5 text-xs bg-slate-50 border border-slate-200 rounded-lg text-slate-800 placeholder-slate-400 focus:bg-white focus:outline-none focus:ring-1 focus:ring-purple-600"
                              />

                              <button
                                onClick={() => handleSaveActualAttendance(rec.memberId)}
                                disabled={!currentEdit.actualStatus || currentEdit.saving}
                                title={t('btn.save')}
                                className={`p-1.5 rounded-lg border text-xs font-bold transition-all shrink-0 cursor-pointer ${
                                  currentEdit.actualStatus
                                    ? 'bg-purple-50 hover:bg-purple-100 text-purple-700 border-purple-200'
                                    : 'bg-slate-50 text-slate-400 border-slate-200 cursor-not-allowed'
                                }`}
                              >
                                {currentEdit.saving ? (
                                  <div className="w-3.5 h-3.5 border-2 border-purple-600 border-t-transparent rounded-full animate-spin" />
                                ) : (
                                  <Save className="w-3.5 h-3.5" />
                                )}
                              </button>
                            </div>
                          </td>

                        </tr>
                      );
                    })
                  )}
                </tbody>
              </table>
            </div>

          </div>
        </div>
      )}

    </div>
  );
};
