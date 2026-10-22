import React, { useState, useMemo } from 'react';
import { Meeting, AttendanceRecord, AttendanceStatus, CouncilMember } from '../types';
import { useLanguage } from '../i18n/LanguageContext';
import { formatCouncilPosition } from '../i18n/translations';
import { UserAvatar } from './UserAvatar';
import { getUpcomingMeetings, getPastMeetings, getEarliestUpcomingMeeting } from '../lib/meetingUtils';
import { copyToClipboard } from '../services/secretaryAgentService';
import {
  Users,
  UserCheck,
  UserX,
  Clock,
  HelpCircle,
  Search,
  Filter,
  Calendar,
  History,
  ShieldCheck,
  Copy,
  Check,
  AlertCircle,
  MapPin,
  ChevronDown,
  Info,
  CalendarDays
} from 'lucide-react';

interface SecretaryAttendanceMonitoringProps {
  meetings: Meeting[];
  attendanceRecords: AttendanceRecord[];
  councilMembers: CouncilMember[];
  isAttendanceLoading?: boolean;
}

export const SecretaryAttendanceMonitoring: React.FC<SecretaryAttendanceMonitoringProps> = ({
  meetings,
  attendanceRecords,
  councilMembers,
  isAttendanceLoading = false
}) => {
  const { t, language } = useLanguage();
  const [meetingCategoryTab, setMeetingCategoryTab] = useState<'upcoming' | 'past'>('upcoming');
  const [selectedMeetingId, setSelectedMeetingId] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<'all' | 'attending' | 'not_attending' | 'maybe' | 'pending'>('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [isCopied, setIsCopied] = useState(false);

  // Helper to translate meeting category
  const getCategoryLabel = (category?: string) => {
    switch (category) {
      case 'plenary': return t('category.plenary');
      case 'education': return t('category.education');
      case 'planning': return t('category.planning');
      case 'finance': return t('category.finance');
      case 'city_event':
      case 'cityEvent':
      case 'municipalEvent': return t('category.cityEvent');
      default: return category || t('category.plenary');
    }
  };

  // Group meetings into upcoming and past
  const upcomingMeetings = useMemo(() => getUpcomingMeetings(meetings), [meetings]);
  const pastMeetings = useMemo(() => getPastMeetings(meetings), [meetings]);

  const activeMeetingList = meetingCategoryTab === 'upcoming' ? upcomingMeetings : pastMeetings;

  // Active meeting determination
  const selectedMeeting = useMemo(() => {
    if (selectedMeetingId) {
      const found = meetings.find((m) => m.id === selectedMeetingId);
      if (found) return found;
    }
    if (meetingCategoryTab === 'upcoming') {
      return upcomingMeetings[0] || pastMeetings[0] || meetings[0] || null;
    }
    return pastMeetings[0] || upcomingMeetings[0] || meetings[0] || null;
  }, [selectedMeetingId, meetingCategoryTab, meetings, upcomingMeetings, pastMeetings]);

  // Build full member attendance status list for the selected meeting
  const effectiveMeetingRoster = useMemo(() => {
    if (!selectedMeeting) return [];

    // Map existing records specifically for this meetingId
    const currentMeetingRecords = attendanceRecords.filter((r) => r.meetingId === selectedMeeting.id);
    const recordByMemberId = new Map<string, AttendanceRecord>();
    currentMeetingRecords.forEach((r) => {
      if (r.memberId) {
        recordByMemberId.set(r.memberId, r);
      }
    });

    return councilMembers.map((member) => {
      const record = recordByMemberId.get(member.id);
      if (record) {
        return {
          memberId: member.id,
          memberName: member.name || record.memberName || t('attendance.defaultMemberRole'),
          memberRole: member.role || record.memberRole || t('attendance.defaultMemberRole'),
          memberAvatar: member.avatar,
          memberEmail: member.email,
          status: record.status as AttendanceStatus,
          note: record.note || '',
          updatedAt: record.updatedAt || '-'
        };
      }
      return {
        memberId: member.id,
        memberName: member.name || t('attendance.defaultMemberRole'),
        memberRole: member.role || t('attendance.defaultMemberRole'),
        memberAvatar: member.avatar,
        memberEmail: member.email,
        status: 'pending' as AttendanceStatus,
        note: '',
        updatedAt: '-'
      };
    });
  }, [selectedMeeting, attendanceRecords, councilMembers, t]);

  // Statistics calculation for the active meeting
  const totalCount = effectiveMeetingRoster.length;
  const attendingCount = effectiveMeetingRoster.filter((r) => r.status === 'attending').length;
  const notAttendingCount = effectiveMeetingRoster.filter((r) => r.status === 'not_attending').length;
  const maybeCount = effectiveMeetingRoster.filter((r) => r.status === 'maybe').length;
  const pendingCount = effectiveMeetingRoster.filter((r) => r.status === 'pending').length;

  const attendingPercent = totalCount > 0 ? Math.round((attendingCount / totalCount) * 100) : 0;
  const notAttendingPercent = totalCount > 0 ? Math.round((notAttendingCount / totalCount) * 100) : 0;
  const pendingPercent = totalCount > 0 ? Math.round((pendingCount / totalCount) * 100) : 0;

  // Filtered members list
  const filteredRoster = useMemo(() => {
    return effectiveMeetingRoster.filter((item) => {
      const matchesFilter = statusFilter === 'all' || item.status === statusFilter;
      const q = searchQuery.trim().toLowerCase();
      const posLabel = formatCouncilPosition(item.memberRole, undefined, t).toLowerCase();
      const matchesSearch =
        !q ||
        item.memberName.toLowerCase().includes(q) ||
        posLabel.includes(q) ||
        (item.memberRole && item.memberRole.toLowerCase().includes(q)) ||
        (item.note && item.note.toLowerCase().includes(q));
      return matchesFilter && matchesSearch;
    });
  }, [effectiveMeetingRoster, statusFilter, searchQuery, t]);

  // Format attendance text for clipboard export
  const handleCopySummary = async () => {
    if (!selectedMeeting) return;

    const attendingMembers = effectiveMeetingRoster.filter((r) => r.status === 'attending');
    const notAttendingMembers = effectiveMeetingRoster.filter((r) => r.status === 'not_attending');
    const maybeMembers = effectiveMeetingRoster.filter((r) => r.status === 'maybe');
    const pendingMembers = effectiveMeetingRoster.filter((r) => r.status === 'pending');

    const lines: string[] = [];
    lines.push(`📋 ${t('agent.monitoringTitle')}: ${selectedMeeting.title}`);
    lines.push(`📅 ${t('meeting.date')}: ${selectedMeeting.date} | ⏰ ${t('meeting.time')}: ${selectedMeeting.time}`);
    if (selectedMeeting.location) {
      lines.push(`📍 ${t('meeting.location')}: ${selectedMeeting.location}`);
    }
    lines.push('--------------------------------------------------');
    lines.push(`📊 ${t('agent.statTotalMembers')}: ${totalCount}`);
    lines.push(`✅ ${t('agent.statAttending')}: ${attendingCount} (${attendingPercent}%)`);
    lines.push(`❌ ${t('agent.statNotAttending')}: ${notAttendingCount} (${notAttendingPercent}%)`);
    if (maybeCount > 0) {
      lines.push(`❓ ${t('agent.statMaybe')}: ${maybeCount}`);
    }
    lines.push(`⏳ ${t('agent.statUnanswered')} (${t('agent.needsFollowUpBadge')}): ${pendingCount} (${pendingPercent}%)`);
    lines.push(`📊 ${t('agent.quorumStatus')}: ${attendingCount}/${totalCount} (${attendingPercent}%)`);
    lines.push('--------------------------------------------------');

    if (attendingMembers.length > 0) {
      lines.push(`\n[${t('agent.filterAttending')} (${attendingMembers.length})]:`);
      attendingMembers.forEach((m) => {
        const role = formatCouncilPosition(m.memberRole, undefined, t);
        lines.push(`• ${m.memberName}${role ? ` (${role})` : ''}${m.note ? ` - ${t('agent.colNote')}: ${m.note}` : ''}`);
      });
    }

    if (notAttendingMembers.length > 0) {
      lines.push(`\n[${t('agent.filterNotAttending')} (${notAttendingMembers.length})]:`);
      notAttendingMembers.forEach((m) => {
        const role = formatCouncilPosition(m.memberRole, undefined, t);
        lines.push(`• ${m.memberName}${role ? ` (${role})` : ''}${m.note ? ` - ${t('agent.colNote')}: ${m.note}` : ''}`);
      });
    }

    if (maybeMembers.length > 0) {
      lines.push(`\n[${t('agent.filterMaybe')} (${maybeMembers.length})]:`);
      maybeMembers.forEach((m) => {
        const role = formatCouncilPosition(m.memberRole, undefined, t);
        lines.push(`• ${m.memberName}${role ? ` (${role})` : ''}${m.note ? ` - ${t('agent.colNote')}: ${m.note}` : ''}`);
      });
    }

    if (pendingMembers.length > 0) {
      lines.push(`\n[${t('agent.filterUnanswered')} - ${t('agent.needsFollowUpBadge')} (${pendingMembers.length})]:`);
      pendingMembers.forEach((m) => {
        const role = formatCouncilPosition(m.memberRole, undefined, t);
        lines.push(`• ${m.memberName}${role ? ` (${role})` : ''}`);
      });
    }

    const textToCopy = lines.join('\n');
    const ok = await copyToClipboard(textToCopy);
    if (ok) {
      setIsCopied(true);
      setTimeout(() => setIsCopied(false), 2500);
    }
  };

  return (
    <div className="space-y-6" dir="rtl">
      {/* Section Header */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-5 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-indigo-50 text-indigo-700 rounded-xl">
              <Users className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-lg sm:text-xl font-extrabold text-slate-900 tracking-tight">
                {t('agent.monitoringTitle')}
              </h2>
              <p className="text-xs text-slate-500 mt-0.5">
                {t('agent.monitoringSubtitle')}
              </p>
            </div>
          </div>
        </div>

        {selectedMeeting && (
          <button
            type="button"
            onClick={handleCopySummary}
            className={`inline-flex items-center gap-2 px-3.5 py-2 rounded-xl text-xs font-bold transition-all border ${
              isCopied
                ? 'bg-emerald-50 text-emerald-700 border-emerald-300'
                : 'bg-slate-100 hover:bg-slate-200 text-slate-800 border-slate-200 shadow-xs'
            }`}
          >
            {isCopied ? <Check className="w-4 h-4 text-emerald-600" /> : <Copy className="w-4 h-4 text-slate-600" />}
            <span>{isCopied ? t('agent.attendanceSummaryCopied') : t('agent.copyAttendanceSummary')}</span>
          </button>
        )}
      </div>

      {/* Meeting Selection & Category Tabs */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-4 shadow-xs space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-100 pb-3">
          {/* Upcoming vs Past Toggle */}
          <div className="inline-flex p-1 bg-slate-100 rounded-xl border border-slate-200">
            <button
              type="button"
              onClick={() => {
                setMeetingCategoryTab('upcoming');
                if (upcomingMeetings.length > 0) {
                  setSelectedMeetingId(upcomingMeetings[0].id);
                }
              }}
              className={`flex items-center gap-2 px-3.5 py-1.5 rounded-lg text-xs font-bold transition-all ${
                meetingCategoryTab === 'upcoming'
                  ? 'bg-white text-blue-700 shadow-xs'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <CalendarDays className="w-4 h-4" />
              <span>{t('agent.upcomingMeetingsTab')}</span>
              <span className="text-[10px] px-1.5 py-0.5 rounded-full bg-blue-100 text-blue-800 font-extrabold">
                {upcomingMeetings.length}
              </span>
            </button>

            <button
              type="button"
              onClick={() => {
                setMeetingCategoryTab('past');
                if (pastMeetings.length > 0) {
                  setSelectedMeetingId(pastMeetings[0].id);
                }
              }}
              className={`flex items-center gap-2 px-3.5 py-1.5 rounded-lg text-xs font-bold transition-all ${
                meetingCategoryTab === 'past'
                  ? 'bg-white text-indigo-700 shadow-xs'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <History className="w-4 h-4" />
              <span>{t('agent.pastMeetingsTab')}</span>
              <span className="text-[10px] px-1.5 py-0.5 rounded-full bg-slate-200 text-slate-700 font-extrabold">
                {pastMeetings.length}
              </span>
            </button>
          </div>

          {/* Meeting Selector Dropdown for current category */}
          {activeMeetingList.length > 0 && (
            <div className="flex items-center gap-2">
              <label htmlFor="agent-meeting-select" className="text-xs font-bold text-slate-600 shrink-0">
                {t('agent.selectMeetingPrompt')}
              </label>
              <div className="relative min-w-[240px]">
                <select
                  id="agent-meeting-select"
                  value={selectedMeeting?.id || ''}
                  onChange={(e) => setSelectedMeetingId(e.target.value)}
                  className="w-full appearance-none pl-8 pr-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-xs font-bold text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500 cursor-pointer truncate"
                >
                  {activeMeetingList.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.date} - {m.title}
                    </option>
                  ))}
                </select>
                <ChevronDown className="w-4 h-4 text-slate-400 absolute left-2.5 top-1/2 -translate-y-1/2 pointer-events-none" />
              </div>
            </div>
          )}
        </div>

        {/* Selected Meeting Info Banner */}
        {selectedMeeting ? (
          <div className="bg-slate-900 text-white rounded-xl p-4 sm:p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <span className="text-[11px] font-extrabold text-blue-300 bg-blue-950/80 border border-blue-400/30 px-2.5 py-0.5 rounded-full">
                  {getCategoryLabel(selectedMeeting.category)}
                </span>
                {meetingCategoryTab === 'upcoming' ? (
                  <span className="text-[11px] font-bold text-emerald-300 bg-emerald-950/60 border border-emerald-500/30 px-2 py-0.5 rounded-full">
                    {t('agent.upcomingMeetingsTab')}
                  </span>
                ) : (
                  <span className="text-[11px] font-bold text-slate-300 bg-slate-800 border border-slate-700 px-2 py-0.5 rounded-full">
                    {t('agent.pastMeetingsTab')}
                  </span>
                )}
              </div>
              <h3 className="text-base sm:text-lg font-bold text-white">
                {selectedMeeting.title}
              </h3>
              <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-slate-300 pt-0.5">
                <span className="flex items-center gap-1">
                  <Calendar className="w-3.5 h-3.5 text-blue-400" />
                  {selectedMeeting.date}
                </span>
                <span className="flex items-center gap-1">
                  <Clock className="w-3.5 h-3.5 text-amber-400" />
                  {selectedMeeting.time}
                </span>
                {selectedMeeting.location && (
                  <span className="flex items-center gap-1">
                    <MapPin className="w-3.5 h-3.5 text-emerald-400" />
                    {selectedMeeting.location}
                  </span>
                )}
              </div>
            </div>

            {selectedMeeting.requiredResponseBy && (
              <div className="bg-slate-800/90 border border-slate-700 p-2.5 rounded-xl text-right sm:text-left self-start sm:self-auto shrink-0">
                <span className="text-[10px] text-slate-400 block font-medium">{t('attendance.deadlineLabel')}</span>
                <span className="text-xs font-bold text-amber-300">{selectedMeeting.requiredResponseBy}</span>
              </div>
            )}
          </div>
        ) : (
          <div className="text-center py-8 text-slate-500">
            <AlertCircle className="w-8 h-8 mx-auto mb-2 text-slate-400" />
            <p className="text-xs font-medium">
              {meetingCategoryTab === 'upcoming'
                ? t('agent.noUpcomingMeetings')
                : t('agent.noPastMeetings')}
            </p>
          </div>
        )}
      </div>

      {selectedMeeting && (
        <>
          {/* Summary Metric Cards */}
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3.5">
            {/* Total Members */}
            <div className="bg-white rounded-2xl border border-slate-200/80 p-4 shadow-xs space-y-1">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-slate-600">{t('agent.statTotalMembers')}</span>
                <Users className="w-4 h-4 text-slate-400" />
              </div>
              <div className="text-2xl font-black text-slate-900">{totalCount}</div>
              <p className="text-[11px] text-slate-500 font-medium">100% {t('position.council_member')}</p>
            </div>

            {/* Attending */}
            <div className="bg-white rounded-2xl border border-emerald-200/80 p-4 shadow-xs space-y-1 relative overflow-hidden">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-emerald-800">{t('agent.statAttending')}</span>
                <div className="p-1.5 bg-emerald-100 text-emerald-700 rounded-lg">
                  <UserCheck className="w-4 h-4" />
                </div>
              </div>
              <div className="flex items-baseline gap-1.5">
                <span className="text-2xl font-black text-emerald-950">{attendingCount}</span>
                <span className="text-xs text-emerald-700 font-bold">({attendingPercent}%)</span>
              </div>
              <div className="absolute bottom-0 left-0 right-0 h-1 bg-emerald-500" />
            </div>

            {/* Not Attending */}
            <div className="bg-white rounded-2xl border border-rose-200/80 p-4 shadow-xs space-y-1 relative overflow-hidden">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-rose-800">{t('agent.statNotAttending')}</span>
                <div className="p-1.5 bg-rose-100 text-rose-700 rounded-lg">
                  <UserX className="w-4 h-4" />
                </div>
              </div>
              <div className="flex items-baseline gap-1.5">
                <span className="text-2xl font-black text-rose-950">{notAttendingCount}</span>
                <span className="text-xs text-rose-700 font-bold">({notAttendingPercent}%)</span>
              </div>
              <div className="absolute bottom-0 left-0 right-0 h-1 bg-rose-500" />
            </div>

            {/* Unanswered / Needs Follow Up */}
            <div className="bg-white rounded-2xl border border-amber-200/80 p-4 shadow-xs space-y-1 relative overflow-hidden">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-amber-900">{t('agent.statUnanswered')}</span>
                <span className="text-[10px] font-extrabold px-1.5 py-0.5 bg-amber-100 text-amber-800 rounded-md border border-amber-300">
                  {t('agent.needsFollowUpBadge')}
                </span>
              </div>
              <div className="flex items-baseline gap-1.5">
                <span className="text-2xl font-black text-amber-950">{pendingCount}</span>
                <span className="text-xs text-amber-800 font-bold">({pendingPercent}%)</span>
                {maybeCount > 0 && (
                  <span className="text-[11px] text-slate-500 mr-1">
                    (+{maybeCount} {t('agent.statMaybe')})
                  </span>
                )}
              </div>
              <div className="absolute bottom-0 left-0 right-0 h-1 bg-amber-500" />
            </div>
          </div>

          {/* Attendance Balance Bar */}
          <div className="bg-white rounded-2xl border border-slate-200/80 p-4 shadow-xs space-y-2">
            <div className="flex items-center justify-between text-xs font-bold">
              <span className="flex items-center gap-1.5 text-slate-800">
                <ShieldCheck className="w-4 h-4 text-blue-700" />
                {t('agent.quorumStatus')}
              </span>
              <span className={totalCount > 0 && attendingCount >= Math.ceil(totalCount / 2) ? 'text-emerald-700 font-extrabold' : 'text-amber-700 font-bold'}>
                {totalCount > 0 && attendingCount >= Math.ceil(totalCount / 2) ? t('agent.quorumAchieved') : t('agent.quorumPending')} ({attendingCount}/{totalCount})
              </span>
            </div>
            
            <div className="w-full bg-slate-100 rounded-full h-2.5 overflow-hidden flex">
              <div 
                style={{ width: `${Math.min(100, (attendingCount / (totalCount || 1)) * 100)}%` }} 
                className="bg-emerald-500 transition-all duration-300"
                title={`${t('agent.statAttending')}: ${attendingCount}`}
              />
              <div 
                style={{ width: `${Math.min(100, (maybeCount / (totalCount || 1)) * 100)}%` }} 
                className="bg-amber-400 transition-all duration-300"
                title={`${t('agent.statMaybe')}: ${maybeCount}`}
              />
              <div 
                style={{ width: `${Math.min(100, (notAttendingCount / (totalCount || 1)) * 100)}%` }} 
                className="bg-rose-400 transition-all duration-300"
                title={`${t('agent.statNotAttending')}: ${notAttendingCount}`}
              />
            </div>
          </div>

          {/* Filter & Search Bar */}
          <div className="bg-white rounded-2xl border border-slate-200/80 p-4 shadow-xs space-y-3">
            <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3">
              {/* Search Box */}
              <div className="relative flex-1">
                <Search className="w-4 h-4 text-slate-400 absolute right-3 top-1/2 -translate-y-1/2" />
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder={t('agent.searchPlaceholder')}
                  className="w-full pr-9 pl-4 py-2 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-800 placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
              </div>

              {/* Status Filter Chips */}
              <div className="flex flex-wrap items-center gap-1.5">
                <button
                  type="button"
                  onClick={() => setStatusFilter('all')}
                  className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
                    statusFilter === 'all'
                      ? 'bg-slate-900 text-white shadow-xs'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                  }`}
                >
                  {t('agent.filterAll')} ({totalCount})
                </button>

                <button
                  type="button"
                  onClick={() => setStatusFilter('attending')}
                  className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
                    statusFilter === 'attending'
                      ? 'bg-emerald-600 text-white shadow-xs'
                      : 'bg-emerald-50 text-emerald-800 hover:bg-emerald-100'
                  }`}
                >
                  {t('agent.filterAttending')} ({attendingCount})
                </button>

                <button
                  type="button"
                  onClick={() => setStatusFilter('not_attending')}
                  className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
                    statusFilter === 'not_attending'
                      ? 'bg-rose-600 text-white shadow-xs'
                      : 'bg-rose-50 text-rose-800 hover:bg-rose-100'
                  }`}
                >
                  {t('agent.filterNotAttending')} ({notAttendingCount})
                </button>

                {maybeCount > 0 && (
                  <button
                    type="button"
                    onClick={() => setStatusFilter('maybe')}
                    className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
                      statusFilter === 'maybe'
                        ? 'bg-amber-600 text-white shadow-xs'
                        : 'bg-amber-50 text-amber-800 hover:bg-amber-100'
                    }`}
                  >
                    {t('agent.filterMaybe')} ({maybeCount})
                  </button>
                )}

                <button
                  type="button"
                  onClick={() => setStatusFilter('pending')}
                  className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all ${
                    statusFilter === 'pending'
                      ? 'bg-amber-800 text-white shadow-xs'
                      : 'bg-amber-50 text-amber-900 hover:bg-amber-100 border border-amber-200'
                  }`}
                >
                  {t('agent.filterUnanswered')} ({pendingCount})
                </button>
              </div>
            </div>

            {/* Detailed Member Roster Table */}
            <div className="overflow-x-auto rounded-xl border border-slate-200">
              <table className="w-full text-right text-xs">
                <thead className="bg-slate-50 border-b border-slate-200 text-slate-600 font-bold">
                  <tr>
                    <th className="p-3.5">{t('agent.colMember')}</th>
                    <th className="p-3.5">{t('agent.colPosition')}</th>
                    <th className="p-3.5">{t('agent.colStatus')}</th>
                    <th className="p-3.5">{t('agent.colNote')}</th>
                    <th className="p-3.5">{t('agent.colLastUpdated')}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 bg-white">
                  {filteredRoster.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="text-center py-8 text-slate-400">
                        <Info className="w-5 h-5 mx-auto mb-1 opacity-50" />
                        <span>{t('attendance.noMatchingRecords')}</span>
                      </td>
                    </tr>
                  ) : (
                    filteredRoster.map((item) => {
                      const positionLabel = formatCouncilPosition(item.memberRole, undefined, t);
                      return (
                        <tr key={item.memberId} className="hover:bg-slate-50/80 transition-colors">
                          {/* Member */}
                          <td className="p-3.5">
                            <div className="flex items-center gap-2.5">
                              <UserAvatar
                                name={item.memberName}
                                avatarUrl={item.memberAvatar}
                                size="sm"
                              />
                              <div>
                                <span className="font-bold text-slate-900 block">{item.memberName}</span>
                                {item.memberEmail && (
                                  <span className="text-[10px] text-slate-400 font-normal">{item.memberEmail}</span>
                                )}
                              </div>
                            </div>
                          </td>

                          {/* Position */}
                          <td className="p-3.5 text-slate-600 font-medium">
                            <span className="px-2 py-0.5 bg-slate-100 text-slate-700 rounded-md font-semibold text-[11px]">
                              {positionLabel || item.memberRole || 'חבר/ת מועצה'}
                            </span>
                          </td>

                          {/* Status */}
                          <td className="p-3.5">
                            {item.status === 'attending' && (
                              <span className="inline-flex items-center gap-1.5 px-2.5 py-1 bg-emerald-50 text-emerald-700 border border-emerald-200 rounded-lg font-extrabold text-[11px]">
                                <UserCheck className="w-3.5 h-3.5 text-emerald-600" />
                                <span>{t('agent.statusAttending')}</span>
                              </span>
                            )}

                            {item.status === 'not_attending' && (
                              <span className="inline-flex items-center gap-1.5 px-2.5 py-1 bg-rose-50 text-rose-700 border border-rose-200 rounded-lg font-extrabold text-[11px]">
                                <UserX className="w-3.5 h-3.5 text-rose-600" />
                                <span>{t('agent.statusNotAttending')}</span>
                              </span>
                            )}

                            {item.status === 'maybe' && (
                              <span className="inline-flex items-center gap-1.5 px-2.5 py-1 bg-amber-50 text-amber-700 border border-amber-200 rounded-lg font-extrabold text-[11px]">
                                <HelpCircle className="w-3.5 h-3.5 text-amber-600" />
                                <span>{t('agent.statusMaybe')}</span>
                              </span>
                            )}

                            {item.status === 'pending' && (
                              <div className="inline-flex items-center gap-2">
                                <span className="inline-flex items-center gap-1.5 px-2.5 py-1 bg-slate-100 text-slate-600 border border-slate-200 rounded-lg font-bold text-[11px]">
                                  <Clock className="w-3.5 h-3.5 text-slate-400" />
                                  <span>{t('agent.statusPending')}</span>
                                </span>
                                <span className="inline-flex items-center gap-1 px-2 py-0.5 bg-amber-100 text-amber-900 border border-amber-300 rounded-md font-extrabold text-[10px] animate-pulse">
                                  <AlertCircle className="w-3 h-3 text-amber-700" />
                                  <span>{t('agent.needsFollowUpBadge')}</span>
                                </span>
                              </div>
                            )}
                          </td>

                          {/* Note */}
                          <td className="p-3.5 text-slate-600 max-w-[200px] truncate" title={item.note || ''}>
                            {item.note ? (
                              <span className="text-slate-800 font-medium bg-slate-100 px-2 py-0.5 rounded-md text-[11px] block truncate">
                                {item.note}
                              </span>
                            ) : (
                              <span className="text-slate-400 font-normal">-</span>
                            )}
                          </td>

                          {/* Last Updated */}
                          <td className="p-3.5 text-slate-500 font-mono text-[11px]">
                            {item.updatedAt || '-'}
                          </td>
                        </tr>
                      );
                    })
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
    </div>
  );
};
