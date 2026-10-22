import React, { useState, useEffect } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { Meeting, AttendanceStatus, CouncilMember } from '../types';
import { useLanguage } from '../i18n/LanguageContext';
import { isRsvpWindowOpen, isMoreThan7DaysAway, hasMeetingStarted } from '../lib/meetingUtils';
import { 
  Calendar as CalendarIcon, 
  List, 
  Grid, 
  ChevronRight, 
  ChevronLeft, 
  Clock, 
  MapPin, 
  FileText, 
  CheckCircle2, 
  XCircle, 
  Filter, 
  Download, 
  X, 
  AlertCircle, 
  Edit3,
  Info
} from 'lucide-react';

interface CalendarViewProps {
  meetings: Meeting[];
  userAttendanceMap: Record<string, AttendanceStatus>;
  onUpdateAttendance: (meetingId: string, status: AttendanceStatus) => void;
  currentUser?: CouncilMember;
  onUpdateMeeting?: (updatedMeeting: Meeting) => void;
  initialSelectedMeetingId?: string | null;
  isAttendanceLoading?: boolean;
}

export const CalendarView: React.FC<CalendarViewProps> = ({
  meetings,
  userAttendanceMap,
  onUpdateAttendance,
  currentUser,
  onUpdateMeeting,
  initialSelectedMeetingId,
  isAttendanceLoading = false
}) => {
  const { t } = useLanguage();
  const [viewMode, setViewMode] = useState<'grid' | 'list'>('grid');
  const [selectedCategory, setSelectedCategory] = useState<string>('all');
  const [selectedMeeting, setSelectedMeeting] = useState<Meeting | null>(null);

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

  useEffect(() => {
    if (initialSelectedMeetingId) {
      const found = meetings.find((m) => m.id === initialSelectedMeetingId);
      if (found) {
        setSelectedMeeting(found);
      }
    }
  }, [initialSelectedMeetingId, meetings]);
  
  // Current Month State (defaults to current month/year)
  const [currentDate, setCurrentDate] = useState(() => new Date());

  const year = currentDate.getFullYear();
  const month = currentDate.getMonth(); // 0-indexed

  const currentMonthName = `${t(`month.${month + 1}` as any)} ${year}`;

  const handlePrevMonth = () => {
    setCurrentDate((prev) => new Date(prev.getFullYear(), prev.getMonth() - 1, 1));
  };

  const handleNextMonth = () => {
    setCurrentDate((prev) => new Date(prev.getFullYear(), prev.getMonth() + 1, 1));
  };

  const handleTodayMonth = () => {
    setCurrentDate(new Date());
  };

  // Edit Meeting State
  const [editingMeeting, setEditingMeeting] = useState<Meeting | null>(null);
  const [editTitle, setEditTitle] = useState('');
  const [editCategory, setEditCategory] = useState<'מליאה' | 'ועדת חינוך' | 'ועדת תכנון ובנייה' | 'ועדת כספים' | 'אירוע עירוני'>('מליאה');
  const [editDate, setEditDate] = useState('');
  const [editTime, setEditTime] = useState('');
  const [editLocation, setEditLocation] = useState('');
  const [editDesc, setEditDesc] = useState('');
  const [editAgenda, setEditAgenda] = useState('');

  const handleOpenEdit = (m: Meeting) => {
    setEditingMeeting(m);
    setEditTitle(m.title || '');
    setEditCategory((m.category as any) || 'מליאה');
    setEditDate(m.date || '');
    setEditTime(m.time || '');
    setEditLocation(m.location || '');
    setEditDesc(m.description || '');
    setEditAgenda(Array.isArray(m.agenda) ? m.agenda.join('\n') : (m.agenda || ''));
  };

  const handleSaveEdit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingMeeting) return;
    const updated: Meeting = {
      ...editingMeeting,
      title: editTitle.trim() || 'ישיבת מועצה',
      category: editCategory,
      date: editDate,
      time: editTime,
      location: editLocation,
      description: editDesc,
      agenda: editAgenda.split('\n').filter(Boolean)
    };
    if (onUpdateMeeting) {
      onUpdateMeeting(updated);
    }
    if (selectedMeeting?.id === updated.id) {
      setSelectedMeeting(updated);
    }
    setEditingMeeting(null);
  };

  // Helper to safely extract YYYY-MM-DD without timezone shifts
  const normalizeDateStr = (rawDate: string): string => {
    if (!rawDate) return '';
    if (rawDate.includes('T')) return rawDate.split('T')[0];
    return rawDate.trim();
  };

  // Filter meetings by category
  const filteredMeetings = meetings.filter((m) => {
    if (selectedCategory === 'all') return true;
    return m.category === selectedCategory;
  });

  const categories = ['all', 'מליאה', 'ועדת חינוך', 'ועדת תכנון ובנייה', 'ועדת כספים', 'אירוע עירוני'];

  // Days of week keys for month grid (Sunday to Saturday)
  const daysOfWeekKeys = ['day.sun', 'day.mon', 'day.tue', 'day.wed', 'day.thu', 'day.fri', 'day.sat'] as const;

  // Calculate days in month & first day weekday index (0 = Sunday, 6 = Saturday)
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const firstDayIndex = new Date(year, month, 1).getDay();

  const monthGridDays = Array.from({ length: daysInMonth }, (_, i) => {
    const dayNum = i + 1;
    const monthStr = String(month + 1).padStart(2, '0');
    const dayStr = String(dayNum).padStart(2, '0');
    const dateStr = `${year}-${monthStr}-${dayStr}`;
    const dayMeetings = filteredMeetings.filter((m) => normalizeDateStr(m.date) === dateStr);
    return { dayNum, dateStr, dayMeetings };
  });

  const today = new Date();
  const isCurrentMonth = today.getFullYear() === year && today.getMonth() === month;
  const todayNum = isCurrentMonth ? today.getDate() : -1;

  return (
    <div className="space-y-6 pb-12">
      
      {/* Page Header & View Toggle */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-5 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <div className="p-2 bg-blue-50 text-blue-700 rounded-xl">
              <CalendarIcon className="w-5 h-5" />
            </div>
            <h1 className="text-xl sm:text-2xl font-extrabold text-slate-900 tracking-tight">
              {t('calendar.title')}
            </h1>
          </div>
          <p className="text-xs text-slate-500 mt-1">
            {t('calendar.subtitle')}
          </p>
        </div>

        {/* Controls: Month Switcher & View Switcher */}
        <div className="flex items-center gap-3 flex-wrap">
          
          {/* Month selector controls */}
          <div className="flex items-center gap-2">
            <div className="flex items-center bg-slate-100 p-1 rounded-xl border border-slate-200/80">
              <button 
                onClick={handlePrevMonth}
                className="p-1.5 hover:bg-white rounded-lg text-slate-600 transition-colors cursor-pointer"
                title={t('calendar.prevMonth')}
              >
                <ChevronRight className="w-4 h-4" />
              </button>
              <span className="px-3 font-bold text-xs text-slate-800 min-w-[100px] text-center">{currentMonthName}</span>
              <button 
                onClick={handleNextMonth}
                className="p-1.5 hover:bg-white rounded-lg text-slate-600 transition-colors cursor-pointer"
                title={t('calendar.nextMonth')}
              >
                <ChevronLeft className="w-4 h-4" />
              </button>
            </div>
            {!isCurrentMonth && (
              <button
                onClick={handleTodayMonth}
                className="px-2.5 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-xl text-xs font-bold transition-colors cursor-pointer border border-slate-200/80"
              >
                {t('calendar.today')}
              </button>
            )}
          </div>

          {/* Grid vs List View Toggle */}
          <div className="flex items-center bg-slate-100 p-1 rounded-xl border border-slate-200/80">
            <button
              onClick={() => setViewMode('grid')}
              className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg font-bold text-xs transition-all ${
                viewMode === 'grid'
                  ? 'bg-white text-blue-900 shadow-xs'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <Grid className="w-4 h-4" />
              <span>{t('calendar.monthView')}</span>
            </button>
            <button
              onClick={() => setViewMode('list')}
              className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg font-bold text-xs transition-all ${
                viewMode === 'list'
                  ? 'bg-white text-blue-900 shadow-xs'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <List className="w-4 h-4" />
              <span>{t('calendar.listView')}</span>
            </button>
          </div>

        </div>
      </div>

      {/* Filter Category Chips */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1 scrollbar-none">
        <span className="text-xs font-bold text-slate-500 shrink-0 flex items-center gap-1 pl-1">
          <Filter className="w-3.5 h-3.5" /> {t('calendar.filter')}
        </span>
        {categories.map((cat) => (
          <button
            key={cat}
            onClick={() => setSelectedCategory(cat)}
            className={`px-3 py-1.5 rounded-full text-xs font-bold transition-all shrink-0 border ${
              selectedCategory === cat
                ? 'bg-blue-700 text-white border-blue-700 shadow-xs'
                : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
            }`}
          >
            {cat === 'all' ? t('category.all') : getCategoryLabel(cat)}
          </button>
        ))}
      </div>

      {/* VIEW MODE 1: MONTH GRID VIEW */}
      <AnimatePresence mode="wait">
      {viewMode === 'grid' && (
        <motion.div
          key="calendar-grid-view"
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -10 }}
          transition={{ duration: 0.2, ease: [0.16, 1, 0.3, 1] }}
          className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden"
        >
          
          {/* Days Header */}
          <div className="grid grid-cols-7 border-b border-slate-200 bg-slate-50/80 text-center text-[10px] sm:text-xs font-bold text-slate-700 py-2.5 sm:py-3">
            {daysOfWeekKeys.map((key) => (
              <div key={key} className="truncate px-0.5">{t(key)}</div>
            ))}
          </div>

          {/* Grid Cells */}
          <div className="grid grid-cols-7 auto-rows-fr divide-x divide-y divide-slate-100 bg-slate-50/30">
            
            {/* Blank offset for days before the 1st of the month */}
            {Array.from({ length: firstDayIndex }).map((_, idx) => (
              <div key={`blank-${idx}`} className="min-h-[72px] sm:min-h-[100px] p-1 sm:p-2 bg-slate-100/40 text-slate-300 text-xs">
                {/* empty calendar padding */}
              </div>
            ))}

            {/* Days of the month */}
            {monthGridDays.map(({ dayNum, dateStr, dayMeetings }) => {
              const isToday = dayNum === todayNum;

              return (
                <div
                  key={dayNum}
                  className={`min-h-[76px] sm:min-h-[120px] p-1 sm:p-2 border-slate-100 flex flex-col justify-between transition-colors min-w-0 overflow-hidden ${
                    isToday ? 'bg-blue-50/50 ring-2 ring-blue-500/30 z-10' : 'bg-white hover:bg-slate-50/60'
                  }`}
                >
                  <div className="flex items-center justify-between mb-1 gap-0.5">
                    <span
                      className={`text-[11px] sm:text-xs font-bold w-5 h-5 sm:w-6 sm:h-6 rounded-full flex items-center justify-center shrink-0 ${
                        isToday ? 'bg-blue-700 text-white shadow-xs' : 'text-slate-700'
                      }`}
                    >
                      {dayNum}
                    </span>
                    {dayMeetings.length > 0 && (
                      <span className="text-[9px] sm:text-[10px] font-extrabold text-blue-700 bg-blue-100 px-1 sm:px-1.5 py-0.5 rounded-full shrink-0">
                        {dayMeetings.length}
                      </span>
                    )}
                  </div>

                  {/* Meetings on this day */}
                  <div className="space-y-1 my-0.5 sm:my-1 flex-1 overflow-y-auto max-h-16 sm:max-h-20 min-w-0">
                    {dayMeetings.map((m) => (
                      <div
                        key={m.id}
                        onClick={() => setSelectedMeeting(m)}
                        className={`p-1 sm:p-1.5 rounded-md sm:rounded-lg text-right text-[9px] sm:text-[11px] font-bold cursor-pointer transition-all truncate border ${
                          m.category === 'מליאה'
                            ? 'bg-blue-50 text-blue-900 border-blue-200 hover:bg-blue-100'
                            : m.category === 'אירוע עירוני'
                            ? 'bg-purple-50 text-purple-900 border-purple-200 hover:bg-purple-100'
                            : 'bg-emerald-50 text-emerald-900 border-emerald-200 hover:bg-emerald-100'
                        }`}
                        title={`${m.title} (${m.time})`}
                      >
                        <span className="block truncate">{m.title}</span>
                        <span className="text-[8px] sm:text-[9px] opacity-80 hidden sm:block truncate">{m.time}</span>
                      </div>
                    ))}
                  </div>

                </div>
              );
            })}
          </div>

        </motion.div>
      )}

      {/* VIEW MODE 2: LIST VIEW */}
      {viewMode === 'list' && (
        <motion.div
          key="calendar-list-view"
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -10 }}
          transition={{ duration: 0.2, ease: [0.16, 1, 0.3, 1] }}
          className="space-y-4"
        >
          {filteredMeetings.length === 0 ? (
            <div className="p-12 text-center bg-white rounded-2xl border border-slate-200 text-slate-500">
              {t('calendar.noMeetingsInCategory')}
            </div>
          ) : (
            filteredMeetings.map((meeting) => {
              const status = userAttendanceMap[meeting.id] || 'pending';

              return (
                <div
                  key={meeting.id}
                  className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 sm:p-6 transition-all hover:border-blue-300 space-y-4"
                >
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
                    <div className="flex items-center gap-2.5">
                      <span className="px-3 py-1 bg-blue-50 text-blue-800 text-xs font-bold rounded-full border border-blue-200">
                        {getCategoryLabel(meeting.category)}
                      </span>
                      {meeting.isUrgent && (
                        <span className="px-2.5 py-0.5 bg-rose-100 text-rose-800 text-xs font-bold rounded-full border border-rose-200 flex items-center gap-1">
                          <AlertCircle className="w-3 h-3" /> {t('meeting.urgent')}
                        </span>
                      )}
                    </div>

                    <div className="flex items-center gap-2 text-xs font-bold text-slate-600">
                      <CalendarIcon className="w-4 h-4 text-blue-600" />
                      <span>{meeting.date}</span>
                      <span className="text-slate-300">•</span>
                      <Clock className="w-4 h-4 text-blue-600" />
                      <span>{meeting.time}</span>
                    </div>
                  </div>

                  <div>
                    <h3 
                      onClick={() => setSelectedMeeting(meeting)}
                      className="font-bold text-base sm:text-lg text-slate-900 hover:text-blue-700 cursor-pointer transition-colors"
                    >
                      {meeting.title}
                    </h3>
                    <p className="text-xs text-slate-600 mt-1 leading-relaxed">
                      {meeting.description}
                    </p>
                  </div>

                  <div className="flex items-center gap-2 text-xs text-slate-600 bg-slate-50 p-2.5 rounded-xl border border-slate-200/60">
                    <MapPin className="w-4 h-4 text-slate-500 shrink-0" />
                    <span className="font-semibold">{meeting.location}</span>
                  </div>

                  {/* Attendance Controls & Actions */}
                  <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 pt-2">
                    <div className="flex items-center gap-2">
                      {isRsvpWindowOpen(meeting) ? (
                        <>
                          <span className="text-xs font-bold text-slate-700">{t('meeting.rsvp')}</span>
                          {isAttendanceLoading ? (
                            <span className="inline-flex items-center gap-1.5 text-xs text-blue-700 bg-blue-50 px-2.5 py-1 rounded-full border border-blue-200">
                              <div className="w-3 h-3 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
                              <span>{t('status.loading')}</span>
                            </span>
                          ) : (
                            <>
                              <button
                                onClick={() => onUpdateAttendance(meeting.id, 'attending')}
                                className={`px-3 py-1 rounded-xl text-xs font-bold transition-all ${
                                  status === 'attending'
                                    ? 'bg-emerald-700 text-white shadow-xs'
                                    : 'bg-slate-100 text-slate-700 hover:bg-emerald-50'
                                }`}
                              >
                                {t('attendance.attending')}
                              </button>
                              <button
                                onClick={() => onUpdateAttendance(meeting.id, 'not_attending')}
                                className={`px-3 py-1 rounded-xl text-xs font-bold transition-all ${
                                  status === 'not_attending'
                                    ? 'bg-rose-700 text-white shadow-xs'
                                    : 'bg-slate-100 text-slate-700 hover:bg-rose-50'
                                }`}
                              >
                                {t('attendance.notAttending')}
                              </button>
                            </>
                          )}
                        </>
                      ) : isMoreThan7DaysAway(meeting) ? (
                        <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-xl bg-amber-50 text-amber-800 border border-amber-200/80 text-[11px] font-semibold">
                          <Info className="w-3.5 h-3.5 text-amber-600" />
                          <span>{t('attendance.rsvpWindowNotice')}</span>
                        </div>
                      ) : hasMeetingStarted(meeting) ? (
                        <span className="text-xs text-slate-500 font-medium">הישיבה התקיימה</span>
                      ) : null}
                    </div>

                    <button
                      onClick={() => setSelectedMeeting(meeting)}
                      className="text-xs font-bold text-blue-700 hover:text-blue-900 border border-blue-200 hover:bg-blue-50 px-3 py-1.5 rounded-xl transition-colors"
                    >
                      {t('calendar.viewFullAgenda')}
                    </button>
                  </div>

                </div>
              );
            })
          )}
        </motion.div>
      )}
      </AnimatePresence>

      {/* MEETING DETAILS MODAL */}
      <AnimatePresence>
      {selectedMeeting && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs"
          onClick={() => setSelectedMeeting(null)}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.94, y: 14 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.94, y: 14 }}
            transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
            onClick={(e) => e.stopPropagation()}
            className="bg-white rounded-2xl sm:rounded-3xl max-w-2xl w-full max-h-[90vh] overflow-y-auto p-4 sm:p-8 shadow-2xl border border-slate-200 space-y-5 sm:space-y-6"
          >
            
            {/* Modal Header */}
            <div className="flex items-start justify-between border-b border-slate-100 pb-4">
              <div>
                <span className="px-3 py-1 bg-blue-100 text-blue-800 text-xs font-bold rounded-full border border-blue-200 inline-block mb-2">
                  {getCategoryLabel(selectedMeeting.category)}
                </span>
                <h2 className="font-extrabold text-xl text-slate-900 leading-snug">
                  {selectedMeeting.title}
                </h2>
              </div>
              <div className="flex items-center gap-2">
                {onUpdateMeeting && currentUser?.isAdmin && (
                  <button
                    onClick={() => handleOpenEdit(selectedMeeting)}
                    className="p-1.5 text-slate-500 hover:text-blue-700 hover:bg-blue-50 rounded-xl transition-colors"
                    title={t('calendar.editMeeting')}
                  >
                    <Edit3 className="w-5 h-5" />
                  </button>
                )}
                <button
                  onClick={() => setSelectedMeeting(null)}
                  className="p-1 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100"
                >
                  <X className="w-6 h-6" />
                </button>
              </div>
            </div>

            {/* Time & Location details */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              <div className="p-3 bg-slate-50 rounded-xl border border-slate-200/80 space-y-1">
                <span className="text-slate-400 font-bold block">{t('calendar.meetingTimeHeader')}</span>
                <span className="font-bold text-slate-900">{selectedMeeting.date} | {selectedMeeting.time}</span>
              </div>
              <div className="p-3 bg-slate-50 rounded-xl border border-slate-200/80 space-y-1">
                <span className="text-slate-400 font-bold block">{t('calendar.meetingLocationHeader')}</span>
                <span className="font-bold text-slate-900">{selectedMeeting.location}</span>
              </div>
            </div>

            {/* Description */}
            <div className="space-y-1.5">
              <h4 className="font-bold text-xs text-slate-700">{t('calendar.meetingDescriptionHeader')}</h4>
              <p className="text-xs text-slate-600 leading-relaxed bg-slate-50 p-3.5 rounded-xl border border-slate-200/60">
                {selectedMeeting.description}
              </p>
            </div>

            {/* Agenda Items List */}
            <div className="space-y-2">
              <h4 className="font-bold text-xs text-slate-900 flex items-center gap-2">
                <FileText className="w-4 h-4 text-blue-600" />
                {t('calendar.detailedAgendaHeader')}
              </h4>
              <div className="bg-white rounded-2xl border border-slate-200 divide-y divide-slate-100">
                {selectedMeeting.agenda.map((item, idx) => (
                  <div key={idx} className="p-3 text-xs text-slate-800 flex items-start gap-3">
                    <span className="w-5 h-5 rounded-full bg-blue-50 text-blue-700 font-bold text-[11px] flex items-center justify-center shrink-0">
                      {idx + 1}
                    </span>
                    <span className="leading-relaxed mt-0.5">{item}</span>
                  </div>
                ))}
              </div>
            </div>

            {/* Personal RSVP in Modal (7-Day RSVP Window) */}
            {isRsvpWindowOpen(selectedMeeting) ? (
              <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/80 space-y-3">
                <span className="font-bold text-xs text-slate-800 block">{t('calendar.updateRsvpHeader')}</span>
                <div className="flex items-center gap-2">
                  <button
                    onClick={() => onUpdateAttendance(selectedMeeting.id, 'attending')}
                    className={`flex-1 py-2 rounded-xl text-xs font-bold transition-all ${
                      userAttendanceMap[selectedMeeting.id] === 'attending'
                        ? 'bg-emerald-700 text-white shadow-xs'
                        : 'bg-white text-slate-700 border border-slate-200 hover:bg-emerald-50'
                    }`}
                  >
                    {t('attendance.attending')}
                  </button>
                  <button
                    onClick={() => onUpdateAttendance(selectedMeeting.id, 'not_attending')}
                    className={`flex-1 py-2 rounded-xl text-xs font-bold transition-all ${
                      userAttendanceMap[selectedMeeting.id] === 'not_attending'
                        ? 'bg-rose-700 text-white shadow-xs'
                        : 'bg-white text-slate-700 border border-slate-200 hover:bg-rose-50'
                    }`}
                  >
                    {t('attendance.notAttending')}
                  </button>
                </div>
              </div>
            ) : isMoreThan7DaysAway(selectedMeeting) ? (
              <div className="p-3.5 bg-amber-50/70 rounded-2xl border border-amber-200/80 flex items-center gap-2.5 text-amber-900 text-xs">
                <Info className="w-4 h-4 text-amber-700 shrink-0" />
                <span className="font-semibold">{t('attendance.rsvpWindowNotice')}</span>
              </div>
            ) : hasMeetingStarted(selectedMeeting) ? (
              <div className="p-3 bg-slate-100 rounded-xl border border-slate-200 text-xs text-slate-600 font-medium">
                הישיבה התקיימה / הסתיימה
              </div>
            ) : null}

            {/* Modal Actions */}
            <div className="flex items-center justify-between border-t border-slate-100 pt-4">
              <button
                onClick={() => setSelectedMeeting(null)}
                className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl"
              >
                {t('btn.close')}
              </button>
              
              <button className="px-4 py-2 bg-blue-700 hover:bg-blue-800 text-white font-bold text-xs rounded-xl flex items-center gap-2">
                <Download className="w-4 h-4" />
                <span>{t('calendar.downloadIcal')}</span>
              </button>
            </div>

          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>

      {/* EDIT MEETING MODAL */}
      <AnimatePresence>
      {editingMeeting && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs"
          onClick={() => setEditingMeeting(null)}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.94, y: 14 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.94, y: 14 }}
            transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
            onClick={(e) => e.stopPropagation()}
            className="bg-white rounded-2xl sm:rounded-3xl max-w-lg w-full max-h-[90vh] overflow-y-auto p-4 sm:p-6 shadow-2xl border border-slate-200 space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-bold text-lg text-slate-900 flex items-center gap-2">
                <CalendarIcon className="w-5 h-5 text-blue-700" />
                {t('calendar.editMeetingTitle')}
              </h3>
              <button onClick={() => setEditingMeeting(null)} className="text-slate-400 hover:text-slate-600 font-bold">✕</button>
            </div>

            <form onSubmit={handleSaveEdit} className="space-y-3 text-xs">
              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('calendar.editTitleLabel')}</label>
                <input
                  type="text"
                  required
                  value={editTitle}
                  onChange={(e) => setEditTitle(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('calendar.editCategoryLabel')}</label>
                  <select
                    value={editCategory}
                    onChange={(e) => setEditCategory(e.target.value as any)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  >
                    <option value="מליאה">{t('category.plenary')}</option>
                    <option value="ועדת חינוך">{t('category.education')}</option>
                    <option value="ועדת תכנון ובנייה">{t('category.planning')}</option>
                    <option value="ועדת כספים">{t('category.finance')}</option>
                    <option value="אירוע עירוני">{t('category.municipalEvent')}</option>
                  </select>
                </div>

                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('calendar.editDateLabel')}</label>
                  <input
                    type="date"
                    required
                    value={editDate}
                    onChange={(e) => setEditDate(e.target.value)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('calendar.editTimeLabel')}</label>
                  <input
                    type="text"
                    value={editTime}
                    onChange={(e) => setEditTime(e.target.value)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>

                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('calendar.editLocationLabel')}</label>
                  <input
                    type="text"
                    value={editLocation}
                    onChange={(e) => setEditLocation(e.target.value)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('calendar.editAgendaLabel')}</label>
                <textarea
                  rows={3}
                  value={editAgenda}
                  onChange={(e) => setEditAgenda(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
              </div>

              <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
                <button
                  type="button"
                  onClick={() => setEditingMeeting(null)}
                  className="px-4 py-2 border border-slate-300 rounded-xl text-xs font-bold"
                >
                  {t('btn.cancel')}
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 bg-blue-700 hover:bg-blue-800 text-white rounded-xl text-xs font-bold"
                >
                  {t('btn.saveChanges')}
                </button>
              </div>
            </form>
          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>

    </div>
  );
};

