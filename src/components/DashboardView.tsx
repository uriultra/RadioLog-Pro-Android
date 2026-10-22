import React from 'react';
import { PageId, CouncilMember, Meeting, AttendanceStatus, PlenarySummary, AttendanceRecord } from '../types';
import { useLanguage } from '../i18n/LanguageContext';
import { canAccessSecretaryAgent } from '../lib/secretaryAgentAccess';
import { isRsvpWindowOpen, isMoreThan7DaysAway, hasMeetingStarted } from '../lib/meetingUtils';
import { 
  Calendar, 
  CheckSquare, 
  FileText, 
  Clock, 
  MapPin, 
  ArrowLeft, 
  AlertCircle, 
  CheckCircle2, 
  XCircle, 
  Download,
  Users,
  ChevronLeft,
  Sparkles,
  Vote,
  ExternalLink,
  Bot,
  Info
} from 'lucide-react';

interface DashboardViewProps {
  currentUser: CouncilMember;
  nextMeeting?: Meeting | null;
  upcomingEvents: Meeting[];
  userAttendanceStatus: AttendanceStatus;
  onUpdateAttendance: (meetingId: string, status: AttendanceStatus, note?: string) => void;
  latestSummary?: PlenarySummary | null;
  onNavigate: (page: PageId) => void;
  attendanceRecords?: AttendanceRecord[];
  councilMembers?: CouncilMember[];
  isAttendanceLoading?: boolean;
}

export const DashboardView: React.FC<DashboardViewProps> = ({
  currentUser,
  nextMeeting,
  upcomingEvents,
  userAttendanceStatus,
  onUpdateAttendance,
  latestSummary,
  onNavigate,
  attendanceRecords = [],
  councilMembers = [],
  isAttendanceLoading = false
}) => {
  const { t } = useLanguage();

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

  const totalMembersCount = councilMembers.length;
  const meetingIdToUse = nextMeeting?.id;

  const meetingAttendanceRecords = React.useMemo(() => {
    if (!meetingIdToUse || !attendanceRecords) return [];
    return attendanceRecords.filter((r) => r.meetingId === meetingIdToUse);
  }, [meetingIdToUse, attendanceRecords]);

  const attendingMembersCount = React.useMemo(() => {
    return meetingAttendanceRecords.filter((r) => r.status === 'attending').length;
  }, [meetingAttendanceRecords]);

  const hasAttendanceData = meetingAttendanceRecords.length > 0 && totalMembersCount > 0;
  const attendancePercentage = hasAttendanceData
    ? Math.round((attendingMembersCount / totalMembersCount) * 100)
    : null;
  return (
    <div className="space-y-4 sm:space-y-6 pb-12 min-w-0">
      
      {/* 1. Welcome Message & Quick Overview Header */}
      <div className="relative overflow-hidden rounded-2xl sm:rounded-3xl bg-gradient-to-r from-slate-900 via-blue-950 to-indigo-900 text-white p-5 sm:p-8 shadow-lg">
        <div className="relative z-10 max-w-3xl space-y-2.5">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-2xl sm:rounded-full bg-blue-500/20 border border-blue-400/30 text-blue-200 text-[11px] sm:text-xs font-semibold backdrop-blur-md max-w-full">
            <Sparkles className="w-3.5 h-3.5 text-amber-300 shrink-0" />
            <span className="leading-snug break-words">{t('dashboard.sessionInfo')}</span>
          </div>
          <h1 className="text-xl sm:text-3xl font-black text-white tracking-tight break-words">
            {t('dashboard.welcome')} {currentUser.name} 👋
          </h1>
          <p className="text-xs sm:text-sm text-slate-200/90 leading-relaxed font-normal break-words">
            {t('dashboard.welcomeDesc')}
          </p>
        </div>

        {/* Decorative background blur shapes */}
        <div className="absolute -bottom-10 -left-10 w-64 h-64 bg-blue-500/10 rounded-full blur-3xl pointer-events-none" />
        <div className="absolute -top-10 left-1/3 w-48 h-48 bg-indigo-500/10 rounded-full blur-2xl pointer-events-none" />
      </div>

      {/* 2. Urgent Attendance Request Notice Card (if response required or pending and not loading) */}
      {!isAttendanceLoading && userAttendanceStatus === 'pending' && nextMeeting && (
        <div className="p-4 sm:p-5 rounded-2xl bg-amber-50/90 border border-amber-200/80 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-3 sm:gap-4 animate-pulse">
          <div className="flex items-start gap-3 min-w-0">
            <div className="p-2 bg-amber-100 text-amber-800 rounded-xl shrink-0 mt-0.5">
              <AlertCircle className="w-5 h-5" />
            </div>
            <div className="min-w-0 flex-1">
              <h3 className="font-bold text-sm text-amber-900 break-words">
                {t('dashboard.urgentNoticeTitle')}
              </h3>
              <p className="text-xs text-amber-800 mt-0.5 break-words">
                {nextMeeting.title} • {nextMeeting.date} {t('common.atTime')} {nextMeeting.time}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2 w-full sm:w-auto shrink-0">
            <button
              onClick={() => onUpdateAttendance(nextMeeting.id, 'attending')}
              className="flex-1 sm:flex-none justify-center px-3 py-2 sm:py-1.5 bg-emerald-600 hover:bg-emerald-700 text-white font-bold text-xs rounded-xl shadow-xs transition-colors flex items-center gap-1 whitespace-nowrap"
            >
              <CheckCircle2 className="w-4 h-4 shrink-0" />
              <span>{t('attendance.attending')}</span>
            </button>
            <button
              onClick={() => onUpdateAttendance(nextMeeting.id, 'not_attending')}
              className="flex-1 sm:flex-none justify-center px-3 py-2 sm:py-1.5 bg-rose-600 hover:bg-rose-700 text-white font-bold text-xs rounded-xl shadow-xs transition-colors flex items-center gap-1 whitespace-nowrap"
            >
              <XCircle className="w-4 h-4 shrink-0" />
              <span>{t('attendance.notAttending')}</span>
            </button>
            <button
              onClick={() => onNavigate('attendance')}
              className="w-full sm:w-auto justify-center px-3 py-2 sm:py-1.5 bg-white border border-amber-300 text-amber-900 font-bold text-xs rounded-xl hover:bg-amber-100/50 flex items-center whitespace-nowrap"
            >
              {t('btn.moreDetails')}
            </button>
          </div>
        </div>
      )}

      {/* Main Grid Section */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4 sm:gap-6 min-w-0">
        
        {/* Left 2 Columns: Next Meeting & Latest Plenary Summary */}
        <div className="lg:col-span-2 space-y-4 sm:space-y-6 min-w-0">
          
          {/* 3. Next Meeting Featured Card */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
            <div className="p-4 sm:p-6 border-b border-slate-100 flex items-center justify-between gap-2 flex-wrap">
              <div className="flex items-center gap-2.5 min-w-0">
                <div className="p-2 bg-blue-50 text-blue-700 rounded-xl shrink-0">
                  <Calendar className="w-5 h-5" />
                </div>
                <div className="min-w-0">
                  <h2 className="font-extrabold text-sm sm:text-base text-slate-900 truncate">{t('dashboard.nextMeetingTitle')}</h2>
                  <p className="text-xs text-slate-500 truncate">{t('dashboard.nextMeetingSubtitle')}</p>
                </div>
              </div>
              {nextMeeting && (
                <span className="bg-blue-100 text-blue-800 text-xs font-bold px-2.5 py-1 rounded-full border border-blue-200 shrink-0 whitespace-nowrap">
                  {getCategoryLabel(nextMeeting.category)}
                </span>
              )}
            </div>

            {!nextMeeting ? (
              <div className="p-6 sm:p-8 text-center text-slate-500 text-xs sm:text-sm">
                {t('dashboard.noUpcomingMeetings')}
              </div>
            ) : (
              <div className="p-4 sm:p-6 space-y-4 sm:space-y-5">
              <div>
                <h3 className="font-bold text-base sm:text-lg text-slate-900 leading-snug break-words">
                  {nextMeeting.title}
                </h3>
                <p className="text-xs text-slate-600 mt-1 leading-relaxed break-words">
                  {nextMeeting.description}
                </p>
              </div>

              {/* Date, Time & Location Chips */}
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5 sm:gap-3">
                <div className="p-3 bg-slate-50 rounded-xl border border-slate-200/60 flex items-center gap-2.5 min-w-0">
                  <Calendar className="w-4 h-4 text-blue-600 shrink-0" />
                  <div className="min-w-0 flex-1">
                    <span className="block text-[10px] text-slate-400 font-bold">{t('meeting.date')}</span>
                    <span className="text-xs font-bold text-slate-800 block truncate">{nextMeeting.date}</span>
                  </div>
                </div>

                <div className="p-3 bg-slate-50 rounded-xl border border-slate-200/60 flex items-center gap-2.5 min-w-0">
                  <Clock className="w-4 h-4 text-blue-600 shrink-0" />
                  <div className="min-w-0 flex-1">
                    <span className="block text-[10px] text-slate-400 font-bold">{t('meeting.time')}</span>
                    <span className="text-xs font-bold text-slate-800 block truncate">{nextMeeting.time}</span>
                  </div>
                </div>

                <div className="p-3 bg-slate-50 rounded-xl border border-slate-200/60 flex items-center gap-2.5 min-w-0">
                  <MapPin className="w-4 h-4 text-blue-600 shrink-0" />
                  <div className="min-w-0 flex-1">
                    <span className="block text-[10px] text-slate-400 font-bold">{t('meeting.location')}</span>
                    <span className="text-xs font-bold text-slate-800 truncate block" title={nextMeeting.location}>
                      {nextMeeting.location}
                    </span>
                  </div>
                </div>
              </div>

              {/* Agenda Highlights */}
              <div className="space-y-2">
                <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider">
                  {t('dashboard.agendaHighlights')}
                </h4>
                <ul className="space-y-1.5 pr-2">
                  {nextMeeting.agenda.slice(0, 3).map((item, idx) => (
                    <li key={idx} className="text-xs text-slate-700 flex items-start gap-2">
                      <span className="w-1.5 h-1.5 rounded-full bg-blue-600 mt-1.5 shrink-0" />
                      <span className="break-words min-w-0">{item}</span>
                    </li>
                  ))}
                  {nextMeeting.agenda.length > 3 && (
                    <li className="text-xs text-blue-600 font-bold pt-1">
                      {t('dashboard.moreAgendaPrefix')}{nextMeeting.agenda.length - 3}{t('dashboard.moreAgendaSuffix')}
                    </li>
                  )}
                </ul>
              </div>

              {/* Attendance Quick RSVP controls for this meeting (7-Day RSVP Window) */}
              {isRsvpWindowOpen(nextMeeting) ? (
                <div className="p-3.5 sm:p-4 bg-slate-50/80 rounded-2xl border border-slate-200/80 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="text-xs font-bold text-slate-800">{t('attendance.yourStatus')}</span>
                    {isAttendanceLoading ? (
                      <span className="inline-flex items-center gap-1.5 text-xs font-bold text-blue-700 bg-blue-50 px-2.5 py-1 rounded-full border border-blue-200">
                        <div className="w-3.5 h-3.5 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
                        <span>{t('attendance.loadingStatus')}</span>
                      </span>
                    ) : (
                      <>
                        {userAttendanceStatus === 'attending' && (
                          <span className="inline-flex items-center gap-1 text-xs font-bold text-emerald-700 bg-emerald-100 px-2.5 py-1 rounded-full border border-emerald-200">
                            <CheckCircle2 className="w-3.5 h-3.5 shrink-0" /> {t('attendance.attending')}
                          </span>
                        )}
                        {userAttendanceStatus === 'not_attending' && (
                          <span className="inline-flex items-center gap-1 text-xs font-bold text-rose-700 bg-rose-100 px-2.5 py-1 rounded-full border border-rose-200">
                            <XCircle className="w-3.5 h-3.5 shrink-0" /> {t('attendance.notAttending')}
                          </span>
                        )}
                        {(!userAttendanceStatus || userAttendanceStatus === 'pending' || userAttendanceStatus === 'unanswered') && (
                          <span className="inline-flex items-center gap-1 text-xs font-bold text-slate-600 bg-slate-200 px-2.5 py-1 rounded-full">
                            {t('attendance.unanswered')}
                          </span>
                        )}
                      </>
                    )}
                  </div>

                  <div className="flex items-center gap-1.5 w-full sm:w-auto">
                    <button
                      onClick={() => onUpdateAttendance(nextMeeting.id, 'attending')}
                      className={`flex-1 sm:flex-none px-3 py-2 sm:py-1.5 text-xs font-bold rounded-xl transition-all ${
                        userAttendanceStatus === 'attending'
                          ? 'bg-emerald-700 text-white shadow-xs'
                          : 'bg-white hover:bg-emerald-50 text-slate-700 border border-slate-200'
                      }`}
                    >
                      {t('attendance.attending')}
                    </button>
                    <button
                      onClick={() => onUpdateAttendance(nextMeeting.id, 'not_attending')}
                      className={`flex-1 sm:flex-none px-3 py-2 sm:py-1.5 text-xs font-bold rounded-xl transition-all ${
                        userAttendanceStatus === 'not_attending'
                          ? 'bg-rose-700 text-white shadow-xs'
                          : 'bg-white hover:bg-rose-50 text-slate-700 border border-slate-200'
                      }`}
                    >
                      {t('attendance.notAttending')}
                    </button>
                  </div>
                </div>
              ) : isMoreThan7DaysAway(nextMeeting) ? (
                <div className="p-3.5 bg-amber-50/70 rounded-2xl border border-amber-200/80 flex items-center gap-2.5 text-amber-900 text-xs">
                  <Info className="w-4 h-4 text-amber-700 shrink-0" />
                  <span className="font-semibold">{t('attendance.rsvpWindowNotice')}</span>
                </div>
              ) : hasMeetingStarted(nextMeeting) ? (
                <div className="p-3 bg-slate-100 rounded-xl border border-slate-200 text-xs text-slate-600 font-medium">
                  הישיבה התקיימה / הסתיימה
                </div>
              ) : null}
            </div>
            )}

            <div className="px-4 sm:px-6 py-3 bg-slate-50 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2">
              <button 
                onClick={() => onNavigate('attendance')}
                className="text-xs font-bold text-blue-700 hover:text-blue-900 flex items-center gap-1 text-right"
              >
                <span>{t('dashboard.viewAllAttendance')}</span>
                <ChevronLeft className="w-4 h-4 shrink-0" />
              </button>

              <button className="text-xs font-medium text-slate-600 hover:text-slate-900 flex items-center gap-1 shrink-0">
                <Download className="w-3.5 h-3.5 shrink-0" />
                <span>{t('dashboard.downloadAgendaPdf')}</span>
              </button>
            </div>
          </div>

          {/* 4. Latest Plenary Summary Card */}
          {latestSummary ? (
            <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-4 sm:p-6 space-y-4">
              <div className="flex items-center justify-between gap-2 flex-wrap pb-3 border-b border-slate-100">
                <div className="flex items-center gap-2.5 min-w-0">
                  <div className="p-2 bg-indigo-50 text-indigo-700 rounded-xl shrink-0">
                    <FileText className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-extrabold text-sm sm:text-base text-slate-900 truncate">{t('dashboard.latestSummaryTitle')}</h2>
                    <p className="text-xs text-slate-500 truncate">{t('dashboard.plenaryNum')} {latestSummary.meetingNumber} • {latestSummary.date}</p>
                  </div>
                </div>
                <button 
                  onClick={() => onNavigate('summaries')}
                  className="text-xs font-bold text-blue-700 hover:text-blue-900 flex items-center gap-1 shrink-0"
                >
                  <span>{t('dashboard.allSummaries')}</span>
                  <ChevronLeft className="w-4 h-4 shrink-0" />
                </button>
              </div>

              <h3 className="font-bold text-sm sm:text-base text-slate-900 break-words">
                {latestSummary.title}
              </h3>

              <p className="text-xs text-slate-600 leading-relaxed bg-slate-50 p-3.5 rounded-xl border border-slate-200/60 break-words">
                {latestSummary.summaryText}
              </p>

              {/* Decision / Voting Snippet */}
              {latestSummary.decisions && latestSummary.decisions.length > 0 && (
                <div className="space-y-2">
                  <span className="text-xs font-bold text-slate-700 flex items-center gap-1.5">
                    <Vote className="w-4 h-4 text-indigo-600 shrink-0" />
                    {t('dashboard.keyDecisions')}
                  </span>
                  <div className="space-y-2">
                    {latestSummary.decisions.map((dec) => {
                      const hasExplicitVote = Boolean(
                        dec.hasVote || (dec.votesFor !== undefined && (dec.votesFor > 0 || dec.votesAgainst > 0 || (dec.abstain || 0) > 0))
                      );

                      return (
                        <div key={dec.id} className="p-3 bg-white rounded-xl border border-slate-200/80 flex flex-col sm:flex-row sm:items-center justify-between gap-2 sm:gap-3">
                          <div className="min-w-0 flex-1">
                            <span className="font-bold text-xs text-slate-900 block break-words">{dec.topic}</span>
                            {dec.description && <span className="text-[11px] text-slate-500 block break-words mt-0.5">{dec.description}</span>}
                          </div>
                          {hasExplicitVote && (
                            <div className="flex flex-wrap items-center gap-1.5 shrink-0 text-xs font-bold">
                              <span className="px-2 py-0.5 bg-emerald-50 text-emerald-700 rounded border border-emerald-200 whitespace-nowrap">
                                {t('dashboard.votesFor')} {dec.votesFor || 0}
                              </span>
                              <span className="px-2 py-0.5 bg-rose-50 text-rose-700 rounded border border-rose-200 whitespace-nowrap">
                                {t('dashboard.votesAgainst')} {dec.votesAgainst || 0}
                              </span>
                              {(dec.abstain || 0) > 0 && (
                                <span className="px-2 py-0.5 bg-slate-100 text-slate-700 rounded border border-slate-200 whitespace-nowrap">
                                  {t('dashboard.votesAbstain')} {dec.abstain}
                                </span>
                              )}
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}
            </div>
          ) : (
            <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-4 sm:p-6 space-y-3">
              <div className="flex items-center justify-between gap-2 flex-wrap pb-3 border-b border-slate-100">
                <div className="flex items-center gap-2.5 min-w-0">
                  <div className="p-2 bg-indigo-50 text-indigo-700 rounded-xl shrink-0">
                    <FileText className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <h2 className="font-extrabold text-sm sm:text-base text-slate-900 truncate">{t('dashboard.latestSummaryTitle')}</h2>
                    <p className="text-xs text-slate-500 truncate">{t('dashboard.summariesArchive')}</p>
                  </div>
                </div>
                <button 
                  onClick={() => onNavigate('summaries')}
                  className="text-xs font-bold text-blue-700 hover:text-blue-900 flex items-center gap-1 shrink-0"
                >
                  <span>{t('dashboard.allSummaries')}</span>
                  <ChevronLeft className="w-4 h-4 shrink-0" />
                </button>
              </div>
              <p className="text-xs text-slate-500 py-2">{t('dashboard.noSummariesYet')}</p>
            </div>
          )}

        </div>

        {/* Right 1 Column: Quick Action Buttons & Upcoming Events */}
        <div className="space-y-6">
          
          {/* 5. Quick Action Buttons Card */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 space-y-3">
            <h3 className="font-bold text-sm text-slate-900 border-b border-slate-100 pb-2.5">
              {t('dashboard.quickActions')}
            </h3>
            
            <div className="grid grid-cols-1 gap-2">
              <button
                onClick={() => onNavigate('attendance')}
                className="p-3 bg-slate-50 hover:bg-blue-50/80 border border-slate-200 hover:border-blue-300 rounded-xl text-right transition-all flex items-center justify-between group"
              >
                <div className="flex items-center gap-3">
                  <div className="p-2 bg-emerald-100 text-emerald-800 rounded-lg group-hover:scale-110 transition-transform">
                    <CheckSquare className="w-4 h-4" />
                  </div>
                  <div>
                    <span className="font-bold text-xs text-slate-900 block">{t('dashboard.qaAttendanceTitle')}</span>
                    <span className="text-[10px] text-slate-500">{t('dashboard.qaAttendanceDesc')}</span>
                  </div>
                </div>
                <ChevronLeft className="w-4 h-4 text-slate-400 group-hover:text-blue-700" />
              </button>

              <button
                onClick={() => onNavigate('calendar')}
                className="p-3 bg-slate-50 hover:bg-blue-50/80 border border-slate-200 hover:border-blue-300 rounded-xl text-right transition-all flex items-center justify-between group"
              >
                <div className="flex items-center gap-3">
                  <div className="p-2 bg-blue-100 text-blue-800 rounded-lg group-hover:scale-110 transition-transform">
                    <Calendar className="w-4 h-4" />
                  </div>
                  <div>
                    <span className="font-bold text-xs text-slate-900 block">{t('dashboard.qaCalendarTitle')}</span>
                    <span className="text-[10px] text-slate-500">{t('dashboard.qaCalendarDesc')}</span>
                  </div>
                </div>
                <ChevronLeft className="w-4 h-4 text-slate-400 group-hover:text-blue-700" />
              </button>

              <button
                onClick={() => onNavigate('summaries')}
                className="p-3 bg-slate-50 hover:bg-blue-50/80 border border-slate-200 hover:border-blue-300 rounded-xl text-right transition-all flex items-center justify-between group"
              >
                <div className="flex items-center gap-3">
                  <div className="p-2 bg-indigo-100 text-indigo-800 rounded-lg group-hover:scale-110 transition-transform">
                    <FileText className="w-4 h-4" />
                  </div>
                  <div>
                    <span className="font-bold text-xs text-slate-900 block">{t('dashboard.qaSummariesTitle')}</span>
                    <span className="text-[10px] text-slate-500">{t('dashboard.qaSummariesDesc')}</span>
                  </div>
                </div>
                <ChevronLeft className="w-4 h-4 text-slate-400 group-hover:text-blue-700" />
              </button>

              {currentUser.isAdmin && (
                <button
                  onClick={() => onNavigate('admin')}
                  className="p-3 bg-slate-50 hover:bg-indigo-50/80 border border-slate-200 hover:border-indigo-300 rounded-xl text-right transition-all flex items-center justify-between group"
                >
                  <div className="flex items-center gap-3">
                    <div className="p-2 bg-purple-100 text-purple-800 rounded-lg group-hover:scale-110 transition-transform">
                      <Users className="w-4 h-4" />
                    </div>
                    <div>
                      <span className="font-bold text-xs text-slate-900 block">{t('dashboard.qaAdminTitle')}</span>
                      <span className="text-[10px] text-slate-500">{t('dashboard.qaAdminDesc')}</span>
                    </div>
                  </div>
                  <ChevronLeft className="w-4 h-4 text-slate-400 group-hover:text-indigo-700" />
                </button>
              )}

              {canAccessSecretaryAgent(currentUser) && (
                <button
                  onClick={() => onNavigate('secretary_agent')}
                  className="p-3 bg-gradient-to-r from-blue-50/90 to-indigo-50/90 hover:from-blue-100 hover:to-indigo-100 border border-blue-200 hover:border-blue-300 rounded-xl text-right transition-all flex items-center justify-between group shadow-xs"
                >
                  <div className="flex items-center gap-3">
                    <div className="p-2 bg-blue-600 text-white rounded-lg group-hover:scale-110 transition-transform shadow-xs">
                      <Bot className="w-4 h-4" />
                    </div>
                    <div>
                      <div className="flex items-center gap-1.5">
                        <span className="font-bold text-xs text-blue-950 block">{t('nav.secretaryAgent')}</span>
                        <span className="text-[10px] font-extrabold px-1.5 py-0.2 rounded-full bg-blue-200/80 text-blue-900 border border-blue-300/60">
                          {t('nav.secretaryAgentBadge')}
                        </span>
                      </div>
                      <span className="text-[10px] text-blue-700/80">{t('agent.subtitle')}</span>
                    </div>
                  </div>
                  <ChevronLeft className="w-4 h-4 text-blue-500 group-hover:text-blue-700" />
                </button>
              )}
            </div>
          </div>

          {/* 6. Upcoming Events Sidebar List */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 space-y-4">
            <div className="flex items-center justify-between pb-2 border-b border-slate-100">
              <h3 className="font-bold text-sm text-slate-900">
                {t('dashboard.upcomingEventsTitle')}
              </h3>
              <button 
                onClick={() => onNavigate('calendar')}
                className="text-xs font-bold text-blue-700 hover:underline"
              >
                {t('btn.all')}
              </button>
            </div>

            <div className="space-y-3">
              {upcomingEvents.map((evt) => (
                <div 
                  key={evt.id}
                  onClick={() => onNavigate('calendar')}
                  className="p-3 rounded-xl border border-slate-100 hover:border-blue-200 hover:bg-slate-50/80 transition-all cursor-pointer group"
                >
                  <div className="flex items-center justify-between gap-2 mb-1">
                    <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-slate-100 text-slate-700 group-hover:bg-blue-100 group-hover:text-blue-800">
                      {getCategoryLabel(evt.category)}
                    </span>
                    <span className="text-[11px] font-semibold text-slate-500">
                      {evt.date}
                    </span>
                  </div>
                  <h4 className="font-bold text-xs text-slate-900 group-hover:text-blue-900 transition-colors line-clamp-1">
                    {evt.title}
                  </h4>
                  <div className="flex items-center gap-2 text-[11px] text-slate-500 mt-1">
                    <Clock className="w-3 h-3 text-slate-400" />
                    <span>{evt.time}</span>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* Council Stats Badge */}
          <div className="p-4 rounded-2xl bg-gradient-to-br from-blue-50 to-indigo-50/60 border border-blue-200/60 text-xs space-y-2">
            <div className="font-bold text-blue-950 flex items-center justify-between">
              <span>{t('dashboard.statsAttendanceTitle')}</span>
              <span className="text-blue-700 font-extrabold">
                {attendancePercentage !== null ? `${attendancePercentage}%` : t('attendance.pending')}
              </span>
            </div>
            <p className="text-[11px] text-slate-600 leading-relaxed">
              {attendancePercentage !== null
                ? `${attendingMembersCount}${t('dashboard.statsOutOf')}${totalMembersCount}${t('dashboard.statsConfirmedSuffix')}`
                : t('dashboard.statsNoResponsesYet')}
            </p>
          </div>

        </div>

      </div>

    </div>
  );
};

