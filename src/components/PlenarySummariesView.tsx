import React, { useState, useEffect } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { PlenarySummary, CouncilMember, DecisionItem } from '../types';
import { 
  FileText, 
  Search, 
  Download, 
  Vote, 
  CheckCircle, 
  XCircle, 
  MinusCircle, 
  Users, 
  Calendar, 
  ChevronDown, 
  ChevronUp,
  Tag,
  Share2,
  Bookmark,
  Edit3,
  Plus,
  Trash2,
  Building2,
  PenTool
} from 'lucide-react';
import { SignatureModal } from './SignatureModal';
import { useLanguage } from '../i18n/LanguageContext';
import { formatCouncilPosition } from '../i18n/translations';
import { UserAvatar } from './UserAvatar';

interface PlenarySummariesViewProps {
  summaries: PlenarySummary[];
  currentUser?: CouncilMember;
  councilMembers?: CouncilMember[];
  onUpdateSummary?: (updatedSummary: PlenarySummary) => void;
  onDeleteSummary?: (summaryId: string) => void;
  initialSelectedSummaryId?: string | null;
}

export const PlenarySummariesView: React.FC<PlenarySummariesViewProps> = ({ 
  summaries,
  currentUser,
  councilMembers = [],
  onUpdateSummary,
  onDeleteSummary,
  initialSelectedSummaryId
}) => {
  const { t } = useLanguage();
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedTag, setSelectedTag] = useState<string>('all');
  const [expandedId, setExpandedId] = useState<string | null>(summaries[0]?.id || null);

  useEffect(() => {
    if (initialSelectedSummaryId) {
      const found = summaries.find((s) => s.id === initialSelectedSummaryId);
      if (found) {
        setExpandedId(found.id);
      }
    }
  }, [initialSelectedSummaryId, summaries]);

  // Edit modal state
  const [editingSummary, setEditingSummary] = useState<PlenarySummary | null>(null);
  const [editMeetingNum, setEditMeetingNum] = useState<number>(1);
  const [editDate, setEditDate] = useState<string>('');
  const [editTitle, setEditTitle] = useState<string>('');
  const [editTopics, setEditTopics] = useState<string>('');
  const [editText, setEditText] = useState<string>('');
  const [editCouncilAttendees, setEditCouncilAttendees] = useState<string>('');
  const [editSecretariatAttendees, setEditSecretariatAttendees] = useState<string>('');
  const [editChairpersonMemberId, setEditChairpersonMemberId] = useState<string>('');
  const [editSecretaryMemberId, setEditSecretaryMemberId] = useState<string>('');
  const [editChairpersonName, setEditChairpersonName] = useState<string>('');
  const [editSecretaryName, setEditSecretaryName] = useState<string>('');
  const [editChairpersonSignature, setEditChairpersonSignature] = useState<string>('');
  const [editSecretarySignature, setEditSecretarySignature] = useState<string>('');
  const [editDecisions, setEditDecisions] = useState<DecisionItem[]>([]);

  // Direct signing state
  const [signingTargetSummary, setSigningTargetSummary] = useState<PlenarySummary | null>(null);
  const [signingRole, setSigningRole] = useState<'chairperson' | 'secretary'>('chairperson');
  const [sigModalOpen, setSigModalOpen] = useState<boolean>(false);
  const [toastMsg, setToastMsg] = useState<string | null>(null);

  const showToast = (msg: string) => {
    setToastMsg(msg);
    setTimeout(() => setToastMsg(null), 3000);
  };

  const openDirectSigning = (role: 'chairperson' | 'secretary', s: PlenarySummary) => {
    setSigningTargetSummary(s);
    setSigningRole(role);
    setSigModalOpen(true);
  };

  const tags = ['all', 'תקציב', 'תחבורה', 'חינוך', 'ביטחון', 'קיימות'];
  const tagKeyMap: Record<string, string> = {
    'all': 'summaries.allTopics',
    'תקציב': 'summaries.tagBudget',
    'תחבורה': 'summaries.tagTransport',
    'חינוך': 'summaries.tagEducation',
    'ביטחון': 'summaries.tagSecurity',
    'קיימות': 'summaries.tagSustainability',
  };

  const handleOpenEdit = (s: PlenarySummary) => {
    setEditingSummary(s);
    setEditMeetingNum(s.meetingNumber || 1);
    setEditDate(s.date || '');
    setEditTitle(s.title || '');
    setEditTopics(Array.isArray(s.keyTopics) ? s.keyTopics.join(', ') : (s.keyTopics || ''));
    setEditText(s.summaryText || '');
    setEditCouncilAttendees(Array.isArray(s.councilAttendees) ? s.councilAttendees.join(', ') : '');
    setEditSecretariatAttendees(Array.isArray(s.secretariatAttendees) ? s.secretariatAttendees.join(', ') : '');
    
    const chairName = s.chairpersonName || '';
    setEditChairpersonName(chairName);
    const matchedChair = councilMembers.find(m => m.name === chairName || m.id === chairName);
    setEditChairpersonMemberId(matchedChair?.id || '');

    const secName = s.secretaryName || '';
    setEditSecretaryName(secName);
    const matchedSec = councilMembers.find(m => m.name === secName || m.id === secName);
    setEditSecretaryMemberId(matchedSec?.id || '');

    setEditChairpersonSignature(s.chairpersonSignature || '');
    setEditSecretarySignature(s.secretarySignature || '');
    setEditDecisions(s.decisions ? JSON.parse(JSON.stringify(s.decisions)) : []);
  };

  const selectedEditChairpersonMember = councilMembers.find(m => m.id === editChairpersonMemberId) ||
    (editChairpersonName ? councilMembers.find(m => m.name === editChairpersonName) : undefined);

  const selectedEditSecretaryMember = councilMembers.find(m => m.id === editSecretaryMemberId) ||
    (editSecretaryName ? councilMembers.find(m => m.name === editSecretaryName) : undefined);

  const handleSelectEditChairpersonMember = (memberId: string) => {
    setEditChairpersonMemberId(memberId);
    const member = councilMembers.find(m => m.id === memberId);
    if (member) {
      setEditChairpersonName(member.name);
    } else if (!memberId) {
      setEditChairpersonName('');
    }
  };

  const handleSelectEditSecretaryMember = (memberId: string) => {
    setEditSecretaryMemberId(memberId);
    const member = councilMembers.find(m => m.id === memberId);
    if (member) {
      setEditSecretaryName(member.name);
    } else if (!memberId) {
      setEditSecretaryName('');
    }
  };

  const handleAddDecision = () => {
    setEditDecisions(prev => [
      ...prev,
      {
        id: crypto.randomUUID(),
        topic: '',
        description: '',
        hasVote: false,
        votesFor: 0,
        votesAgainst: 0,
        abstain: 0,
        passed: true
      }
    ]);
  };

  const handleRemoveDecision = (index: number) => {
    setEditDecisions(prev => prev.filter((_, i) => i !== index));
  };

  const handleUpdateDecisionField = (index: number, field: keyof DecisionItem, value: any) => {
    setEditDecisions(prev => prev.map((d, i) => i === index ? { ...d, [field]: value } : d));
  };

  const handleSaveEdit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingSummary) return;

    const councilAttendeesList = editCouncilAttendees
      .split(/,|\n/)
      .map(s => s.trim())
      .filter(Boolean);

    const secretariatAttendeesList = editSecretariatAttendees
      .split(/,|\n/)
      .map(s => s.trim())
      .filter(Boolean);

    const updated: PlenarySummary = {
      ...editingSummary,
      meetingNumber: editMeetingNum,
      date: editDate,
      title: editTitle.trim(),
      keyTopics: editTopics.split(',').map(t => t.trim()).filter(Boolean),
      summaryText: editText.trim(),
      councilAttendees: councilAttendeesList,
      secretariatAttendees: secretariatAttendeesList,
      chairpersonName: editChairpersonName.trim(),
      secretaryName: editSecretaryName.trim(),
      chairpersonSignature: editChairpersonSignature || undefined,
      secretarySignature: editSecretarySignature || undefined,
      decisions: editDecisions
    };

    if (onUpdateSummary) {
      onUpdateSummary(updated);
    }
    setEditingSummary(null);
  };

  const filteredSummaries = summaries.filter((sum) => {
    const matchesSearch = 
      sum.title.includes(searchQuery) || 
      sum.summaryText.includes(searchQuery) ||
      sum.keyTopics.some(t => t.includes(searchQuery));
    
    const matchesTag = selectedTag === 'all' || sum.keyTopics.some(t => t.includes(selectedTag));

    return matchesSearch && matchesTag;
  });

  return (
    <div className="space-y-4 sm:space-y-6 pb-12 dir-rtl text-right min-w-0">
      <AnimatePresence>
        {toastMsg && (
          <motion.div
            initial={{ opacity: 0, y: -10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -10 }}
            className="p-3.5 bg-indigo-900 text-white font-bold text-xs rounded-2xl shadow-lg flex items-center justify-between"
          >
            <span>{toastMsg}</span>
            <button onClick={() => setToastMsg(null)} className="text-white/80 hover:text-white px-1">✕</button>
          </motion.div>
        )}
      </AnimatePresence>
      
      {/* Header */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-4 sm:p-5 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <div className="p-2 bg-indigo-50 text-indigo-700 rounded-xl">
              <FileText className="w-5 h-5" />
            </div>
            <h1 className="text-xl sm:text-2xl font-extrabold text-slate-900 tracking-tight">
              {t('summaries.pageTitle')}
            </h1>
          </div>
          <p className="text-xs text-slate-500 mt-1">
            {t('summaries.subtitle')}
          </p>
        </div>

        {/* Search input */}
        <div className="relative max-w-xs w-full">
          <Search className="w-4 h-4 text-slate-400 absolute right-3 top-2.5 pointer-events-none" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder={t('summaries.searchPlaceholder')}
            className="w-full pr-9 pl-3 py-2 text-xs bg-slate-50 border border-slate-200 rounded-xl focus:bg-white focus:outline-none focus:ring-2 focus:ring-indigo-600"
          />
        </div>
      </div>

      {/* Filter Tag Chips */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1 scrollbar-none">
        <span className="text-xs font-bold text-slate-500 shrink-0 flex items-center gap-1 pl-1">
          <Tag className="w-3.5 h-3.5" /> {t('summaries.topicsLabel')}
        </span>
        {tags.map((tag) => (
          <button
            key={tag}
            onClick={() => setSelectedTag(tag)}
            className={`px-3 py-1.5 rounded-full text-xs font-bold transition-all shrink-0 border ${
              selectedTag === tag
                ? 'bg-indigo-700 text-white border-indigo-700 shadow-xs'
                : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
            }`}
          >
            {tagKeyMap[tag] ? t(tagKeyMap[tag] as any) : tag}
          </button>
        ))}
      </div>

      {/* Protocol Documents Feed */}
      <div className="space-y-8">
        {filteredSummaries.length === 0 ? (
          <div className="p-12 text-center bg-white rounded-2xl border border-slate-200 text-slate-500">
            {t('summaries.noMatchingSummaries')}
          </div>
        ) : (
          filteredSummaries.map((summary) => {
            const isExpanded = expandedId === summary.id;

            // Separate voting items vs non-voting decisions
            const votingDecisions = (summary.decisions || []).filter(
              (d) => d.hasVote || (d.votesFor !== undefined && (d.votesFor > 0 || d.votesAgainst > 0 || (d.abstain || 0) > 0))
            );
            const nonVotingDecisions = (summary.decisions || []).filter(
              (d) => !d.hasVote && (d.votesFor === undefined || (d.votesFor === 0 && d.votesAgainst === 0 && (d.abstain || 0) === 0))
            );

            return (
              <div
                key={summary.id}
                className="bg-white rounded-2xl border-2 border-slate-300 shadow-md overflow-hidden transition-all hover:border-slate-400 border-t-8 border-t-indigo-900"
              >
                {/* Formal Protocol Header */}
                <div className="p-4 sm:p-8 space-y-5 sm:space-y-6 border-b border-slate-200 bg-slate-50/50">
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 sm:gap-4 pb-4 border-b border-slate-200">
                    <div className="flex items-center gap-3 min-w-0">
                      <div className="p-2 sm:p-2.5 bg-indigo-900 text-white rounded-xl shadow-xs shrink-0">
                        <Building2 className="w-5 h-5 sm:w-6 sm:h-6" />
                      </div>
                      <div className="min-w-0">
                        <span className="text-[11px] sm:text-xs font-bold text-slate-500 tracking-wider uppercase block truncate">
                          {t('summaries.stateAndAuthority')}
                        </span>
                        <span className="text-xs sm:text-sm font-extrabold text-indigo-950 block truncate">
                          {t('summaries.officialProtocol')}
                        </span>
                      </div>
                    </div>

                    <div className="flex items-center gap-2 sm:gap-3 flex-wrap">
                      <span className="px-3 py-1 sm:px-3.5 sm:py-1.5 bg-indigo-100 text-indigo-900 text-xs font-extrabold rounded-lg border border-indigo-200">
                        {t('summaries.meetingNumber')} {summary.meetingNumber}
                      </span>
                      {onUpdateSummary && currentUser?.isAdmin && (
                        <button
                          onClick={() => handleOpenEdit(summary)}
                          className="px-3 py-1.5 bg-white border border-slate-300 text-slate-700 hover:text-indigo-900 hover:bg-slate-100 rounded-lg text-xs font-bold transition-colors flex items-center gap-1.5 shadow-2xs cursor-pointer"
                          title={t('summaries.editProtocol')}
                        >
                          <Edit3 className="w-3.5 h-3.5 text-indigo-700" />
                          <span>{t('summaries.editProtocol')}</span>
                        </button>
                      )}
                    </div>
                  </div>

                  {/* Document Title */}
                  <div className="space-y-2">
                    <h2 className="font-extrabold text-lg sm:text-2xl text-slate-900 leading-tight break-words">
                      {summary.title}
                    </h2>
                  </div>

                  {/* Formal Metadata Table / Details */}
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5 sm:gap-3 bg-white p-3 sm:p-4 rounded-xl border border-slate-200 text-xs">
                    <div className="min-w-0">
                      <span className="text-slate-500 font-semibold block mb-0.5 truncate">{t('summaries.meetingDate')}</span>
                      <span className="font-bold text-slate-900 flex items-center gap-1 truncate">
                        <Calendar className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                        <span className="truncate">{summary.date}</span>
                      </span>
                    </div>

                    <div className="min-w-0">
                      <span className="text-slate-500 font-semibold block mb-0.5 truncate">{t('summaries.meetingNumberLabel')}</span>
                      <span className="font-bold text-slate-900 block truncate">{t('summaries.meetingNumber')} {summary.meetingNumber}</span>
                    </div>

                    <div className="min-w-0">
                      <span className="text-slate-500 font-semibold block mb-0.5 truncate">{t('summaries.locationLabel')}</span>
                      <span className="font-bold text-slate-900 block truncate">{summary.location || t('summaries.defaultLocation')}</span>
                    </div>

                    <div className="min-w-0">
                      <span className="text-slate-500 font-semibold block mb-0.5 truncate">{t('summaries.attendeesLabel')}</span>
                      <span className="font-bold text-slate-900 flex items-center gap-1 truncate">
                        <Users className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                        <span className="truncate">
                          {summary.councilAttendees && summary.councilAttendees.length > 0 ? (
                            `${summary.councilAttendees.length} ${t('summaries.councilMembersCount')}`
                          ) : summary.attendeesCount !== undefined ? (
                            `${summary.attendeesCount} ${t('summaries.councilMembersCount')}`
                          ) : (
                            t('summaries.noAttendanceData')
                          )}
                        </span>
                      </span>
                    </div>
                  </div>

                  {/* Topic Badges */}
                  {summary.keyTopics && summary.keyTopics.length > 0 && (
                    <div className="flex items-center gap-2 flex-wrap pt-1">
                      <span className="text-xs font-bold text-slate-500">{t('summaries.agendaTopics')}</span>
                      {summary.keyTopics.map((topic, i) => (
                        <span 
                          key={i} 
                          className="px-2.5 py-0.5 bg-slate-100 text-slate-800 text-[11px] font-bold rounded border border-slate-300"
                        >
                          {topic}
                        </span>
                      ))}
                    </div>
                  )}
                </div>

                {/* Protocol Document Content */}
                <div className="p-4 sm:p-8 space-y-6 sm:space-y-8 bg-white">
                  
                  {/* Section 1: Attendance & Discussion Summary */}
                  <div className="space-y-4">
                    <h3 className="text-sm font-extrabold text-indigo-950 border-b-2 border-slate-200 pb-2 flex items-center gap-2">
                      <span className="bg-indigo-950 text-white w-5 h-5 rounded-full inline-flex items-center justify-center text-xs">1</span>
                      {t('summaries.section1Title')}
                    </h3>

                    {/* Attendance Box */}
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs bg-slate-50 p-4 rounded-xl border border-slate-200">
                      <div>
                        <span className="font-bold text-slate-900 block mb-1.5 flex items-center gap-1">
                          <Users className="w-3.5 h-3.5 text-indigo-700" />
                          {t('summaries.councilAttendees')}
                        </span>
                        {summary.councilAttendees && summary.councilAttendees.length > 0 ? (
                          <div className="flex flex-wrap gap-1">
                            {summary.councilAttendees.map((name, i) => (
                              <span key={i} className="px-2 py-0.5 bg-white border border-slate-200 rounded-md text-slate-800 font-medium text-[11px]">
                                {name}
                              </span>
                            ))}
                          </div>
                        ) : (
                          <span className="text-slate-500 italic">{t('summaries.noCouncilAttendees')}</span>
                        )}
                      </div>

                      <div>
                        <span className="font-bold text-slate-900 block mb-1.5 flex items-center gap-1">
                          <Building2 className="w-3.5 h-3.5 text-indigo-700" />
                          {t('summaries.secretariatAttendees')}
                        </span>
                        {summary.secretariatAttendees && summary.secretariatAttendees.length > 0 ? (
                          <div className="flex flex-wrap gap-1">
                            {summary.secretariatAttendees.map((name, i) => (
                              <span key={i} className="px-2 py-0.5 bg-white border border-slate-200 rounded-md text-slate-800 font-medium text-[11px]">
                                {name}
                              </span>
                            ))}
                          </div>
                        ) : (
                          <span className="text-slate-500 italic">{t('summaries.noSecretariatAttendees')}</span>
                        )}
                      </div>
                    </div>

                    <div className="text-xs sm:text-sm text-slate-800 leading-relaxed space-y-2 whitespace-pre-line bg-slate-50/70 p-5 rounded-xl border border-slate-200 font-sans">
                      {summary.summaryText}
                    </div>
                  </div>

                  {/* Section 2: Non-Voting Decisions / Resolutions (if any) */}
                  {nonVotingDecisions.length > 0 && (
                    <div className="space-y-3">
                      <h3 className="text-sm font-extrabold text-indigo-950 border-b-2 border-slate-200 pb-2 flex items-center gap-2">
                        <span className="bg-indigo-950 text-white w-5 h-5 rounded-full inline-flex items-center justify-center text-xs">2</span>
                        {t('summaries.section2Title')}
                      </h3>
                      <div className="space-y-2.5">
                        {nonVotingDecisions.map((dec, idx) => (
                          <div key={dec.id || idx} className="p-4 bg-slate-50 rounded-xl border border-slate-200 space-y-1">
                            <h4 className="font-bold text-xs sm:text-sm text-slate-900 flex items-center gap-1.5">
                              <span className="text-indigo-700 font-extrabold">•</span>
                              {dec.topic}
                            </h4>
                            {dec.description && (
                              <p className="text-xs text-slate-700 pr-3 leading-relaxed">
                                {dec.description}
                              </p>
                            )}
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* Section 3: Voting Results (ONLY if explicitly provided) */}
                  {votingDecisions.length > 0 && (
                    <div className="space-y-3">
                      <div className="flex items-center justify-between border-b-2 border-slate-200 pb-2">
                        <h3 className="text-sm font-extrabold text-indigo-950 flex items-center gap-2">
                          <span className="bg-indigo-950 text-white w-5 h-5 rounded-full inline-flex items-center justify-center text-xs">
                            {nonVotingDecisions.length > 0 ? '3' : '2'}
                          </span>
                          {t('summaries.votingResultsTitle')} ({votingDecisions.length})
                        </h3>
                        
                        <button
                          onClick={() => setExpandedId(isExpanded ? null : summary.id)}
                          className="text-xs font-bold text-indigo-700 hover:text-indigo-900 flex items-center gap-1 cursor-pointer"
                        >
                          <span>{isExpanded ? t('summaries.collapseVoting') : t('summaries.expandVoting')}</span>
                          {isExpanded ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
                        </button>
                      </div>

                      <div className="space-y-3">
                        {(isExpanded ? votingDecisions : votingDecisions.slice(0, 1)).map((dec) => (
                          <div 
                            key={dec.id} 
                            className="p-4 bg-white rounded-xl border-2 border-slate-200 shadow-2xs space-y-3"
                          >
                            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 border-b border-slate-100 pb-2">
                              <div className="flex items-center gap-2">
                                <span className={`w-2.5 h-2.5 rounded-full ${dec.passed !== false ? 'bg-emerald-500' : 'bg-rose-500'} shrink-0`} />
                                <h4 className="font-extrabold text-xs sm:text-sm text-slate-900">
                                  {dec.topic}
                                </h4>
                              </div>

                              {/* Vote breakdown badges */}
                              <div className="flex items-center gap-1.5 sm:gap-2 flex-wrap text-xs font-extrabold">
                                <span className="px-2 sm:px-2.5 py-1 bg-emerald-50 text-emerald-800 rounded-lg border border-emerald-200 flex items-center gap-1">
                                  <CheckCircle className="w-3.5 h-3.5 text-emerald-600 shrink-0" /> {t('summaries.voteFor')} {dec.votesFor || 0}
                                </span>
                                <span className="px-2 sm:px-2.5 py-1 bg-rose-50 text-rose-800 rounded-lg border border-rose-200 flex items-center gap-1">
                                  <XCircle className="w-3.5 h-3.5 text-rose-600 shrink-0" /> {t('summaries.voteAgainst')} {dec.votesAgainst || 0}
                                </span>
                                {(dec.abstain || 0) > 0 && (
                                  <span className="px-2 sm:px-2.5 py-1 bg-slate-100 text-slate-700 rounded-lg border border-slate-200 flex items-center gap-1">
                                    <MinusCircle className="w-3.5 h-3.5 text-slate-500 shrink-0" /> {t('summaries.voteAbstain')} {dec.abstain}
                                  </span>
                                )}
                              </div>
                            </div>

                            {dec.description && (
                              <p className="text-xs text-slate-700 leading-relaxed pr-2 break-words">
                                {dec.description}
                              </p>
                            )}
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* Permanent Signature Section (ALWAYS PRESENT & FUNCTIONAL) */}
                  <div className="mt-8 sm:mt-12 pt-6 sm:pt-8 border-t-2 border-slate-300 space-y-6">
                    <div className="text-center font-bold text-xs text-slate-500 uppercase tracking-widest">
                      {t('summaries.signatureSectionTitle')}
                    </div>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-6 sm:gap-8 text-center text-slate-800 dir-rtl">
                      {/* Chairperson */}
                      {(() => {
                        const chairMember = councilMembers.find(
                          (m) => m.name === summary.chairpersonName || m.id === summary.chairpersonName
                        );
                        const chairPos = chairMember
                          ? formatCouncilPosition(chairMember.council_position, chairMember.custom_position, t)
                          : null;
                        return (
                          <div className="flex flex-col items-center min-w-0">
                            <div className="w-full max-w-[200px] sm:w-56 min-h-[50px] flex items-center justify-center border-b-2 border-slate-400 mb-2">
                              {summary.chairpersonSignature ? (
                                <img 
                                  src={summary.chairpersonSignature} 
                                  alt={t('summaries.chairpersonSignatureAlt')} 
                                  className="max-h-14 max-w-[170px] object-contain"
                                />
                              ) : (
                                <span className="text-[11px] text-amber-700 bg-amber-50 px-2 py-0.5 rounded border border-amber-200">
                                  {t('summaries.notSignedYet')}
                                </span>
                              )}
                            </div>
                            <span className="font-extrabold text-xs sm:text-sm text-slate-900 break-words">
                              {summary.chairpersonName || t('summaries.chairpersonDefault')}
                            </span>
                            {chairPos && (
                              <span className="text-[11px] font-bold text-indigo-700 mt-0.5">
                                {chairPos}
                              </span>
                            )}
                            <span className="text-[11px] text-slate-500 font-medium">{t('summaries.signatureAndApproval')}</span>
                            {currentUser?.isAdmin && onUpdateSummary && (
                              <button
                                onClick={() => openDirectSigning('chairperson', summary)}
                                className="mt-2 text-[11px] text-indigo-700 hover:text-indigo-900 font-bold underline flex items-center gap-1 cursor-pointer"
                              >
                                <PenTool className="w-3 h-3" />
                                {summary.chairpersonSignature ? t('summaries.updateSigChairperson') : t('summaries.signNowChairperson')}
                              </button>
                            )}
                          </div>
                        );
                      })()}

                      {/* Secretary */}
                      {(() => {
                        const secMember = councilMembers.find(
                          (m) => m.name === summary.secretaryName || m.id === summary.secretaryName
                        );
                        const secPos = secMember
                          ? formatCouncilPosition(secMember.council_position, secMember.custom_position, t)
                          : null;
                        return (
                          <div className="flex flex-col items-center min-w-0">
                            <div className="w-full max-w-[200px] sm:w-56 min-h-[50px] flex items-center justify-center border-b-2 border-slate-400 mb-2">
                              {summary.secretarySignature ? (
                                <img 
                                  src={summary.secretarySignature} 
                                  alt={t('summaries.secretarySignatureAlt')} 
                                  className="max-h-14 max-w-[170px] object-contain"
                                />
                              ) : (
                                <span className="text-[11px] text-amber-700 bg-amber-50 px-2 py-0.5 rounded border border-amber-200">
                                  {t('summaries.notSignedYet')}
                                </span>
                              )}
                            </div>
                            <span className="font-extrabold text-xs sm:text-sm text-slate-900 break-words">
                              {summary.secretaryName || t('summaries.secretaryDefault')}
                            </span>
                            {secPos && (
                              <span className="text-[11px] font-bold text-indigo-700 mt-0.5">
                                {secPos}
                              </span>
                            )}
                            <span className="text-[11px] text-slate-500 font-medium">{t('summaries.signatureAndApproval')}</span>
                            {currentUser?.isAdmin && onUpdateSummary && (
                              <button
                                onClick={() => openDirectSigning('secretary', summary)}
                                className="mt-2 text-[11px] text-indigo-700 hover:text-indigo-900 font-bold underline flex items-center gap-1 cursor-pointer"
                              >
                                <PenTool className="w-3 h-3" />
                                {summary.secretarySignature ? t('summaries.updateSigSecretary') : t('summaries.signNowSecretary')}
                              </button>
                            )}
                          </div>
                        );
                      })()}
                    </div>
                  </div>

                </div>

                {/* Card Footer Actions */}
                <div className="px-4 sm:px-6 py-3 bg-slate-100/80 border-t border-slate-200 flex items-center justify-between gap-2">
                  <div className="flex items-center gap-3">
                    <button 
                      onClick={() => showToast(`${t('summaries.downloadAlert')} ${summary.protocolFile}`)}
                      className="text-xs font-bold text-indigo-900 hover:text-indigo-700 flex items-center gap-1.5 cursor-pointer"
                    >
                      <Download className="w-4 h-4 shrink-0" />
                      <span>{t('summaries.downloadPdf')}</span>
                    </button>
                  </div>

                  <div className="flex items-center gap-2 text-slate-400">
                    <button className="p-1.5 hover:text-slate-600 rounded-lg hover:bg-white cursor-pointer" title={t('summaries.shareProtocol')}>
                      <Share2 className="w-4 h-4" />
                    </button>
                    <button className="p-1.5 hover:text-slate-600 rounded-lg hover:bg-white cursor-pointer" title={t('summaries.saveBookmark')}>
                      <Bookmark className="w-4 h-4" />
                    </button>
                  </div>
                </div>

              </div>
            );
          })
        )}
      </div>

      {/* EDIT SUMMARY MODAL */}
      <AnimatePresence>
      {editingSummary && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs dir-rtl text-right overflow-y-auto"
          onClick={() => setEditingSummary(null)}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.94, y: 14 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.94, y: 14 }}
            transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
            onClick={(e) => e.stopPropagation()}
            className="bg-white rounded-2xl sm:rounded-3xl max-w-2xl w-full p-4 sm:p-8 shadow-2xl border border-slate-200 space-y-5 my-4 sm:my-8 max-h-[90vh] overflow-y-auto"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-extrabold text-lg text-slate-900 flex items-center gap-2">
                <FileText className="w-5 h-5 text-indigo-700" />
                {t('summaries.editModalTitle')}
              </h3>
              <button onClick={() => setEditingSummary(null)} className="text-slate-400 hover:text-slate-600 font-bold text-lg cursor-pointer">✕</button>
            </div>

            <form onSubmit={handleSaveEdit} className="space-y-4 text-xs">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('summaries.editMeetingNumLabel')}</label>
                  <input
                    type="number"
                    value={editMeetingNum}
                    onChange={(e) => setEditMeetingNum(Number(e.target.value))}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                  />
                </div>

                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('summaries.editDateLabel')}</label>
                  <input
                    type="date"
                    value={editDate}
                    onChange={(e) => setEditDate(e.target.value)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                  />
                </div>
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('summaries.editTitleLabel')}</label>
                <input
                  type="text"
                  required
                  value={editTitle}
                  onChange={(e) => setEditTitle(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('summaries.editTopicsLabel')}</label>
                <input
                  type="text"
                  value={editTopics}
                  onChange={(e) => setEditTopics(e.target.value)}
                  placeholder={t('summaries.editTopicsPlaceholder')}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('summaries.editDiscussionLabel')}</label>
                <textarea
                  rows={4}
                  required
                  value={editText}
                  onChange={(e) => setEditText(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600 font-sans"
                />
              </div>

              {/* Attendance & Signatories */}
              <div className="grid grid-cols-2 gap-3 pt-3 border-t border-slate-200">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('summaries.editCouncilAttendeesLabel')}</label>
                  <input
                    type="text"
                    value={editCouncilAttendees}
                    onChange={(e) => setEditCouncilAttendees(e.target.value)}
                    placeholder={t('summaries.editCouncilAttendeesPlaceholder')}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                  />
                </div>

                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('summaries.editSecretariatAttendeesLabel')}</label>
                  <input
                    type="text"
                    value={editSecretariatAttendees}
                    onChange={(e) => setEditSecretariatAttendees(e.target.value)}
                    placeholder={t('summaries.editSecretariatAttendeesPlaceholder')}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                {/* Chairperson Signatory */}
                <div className="bg-slate-50 p-3.5 rounded-xl border border-slate-200 space-y-2.5">
                  <label className="block font-bold text-slate-700 text-xs">{t('admin.chairpersonSignatoryName')}</label>
                  {councilMembers.length === 0 ? (
                    <input
                      type="text"
                      value={editChairpersonName}
                      onChange={(e) => setEditChairpersonName(e.target.value)}
                      placeholder={t('summaries.chairpersonDefault')}
                      className="w-full p-2 bg-white border border-slate-300 rounded-xl text-xs font-bold"
                    />
                  ) : (
                    <select
                      value={editChairpersonMemberId}
                      onChange={(e) => handleSelectEditChairpersonMember(e.target.value)}
                      className="w-full p-2 bg-white border border-slate-300 rounded-xl text-xs font-bold text-slate-800 focus:outline-none focus:ring-2 focus:ring-indigo-600 cursor-pointer"
                    >
                      <option value="">{t('admin.selectMemberPlaceholder')}</option>
                      {councilMembers.map((m) => {
                        const posLabel = formatCouncilPosition(m.council_position, m.custom_position, t);
                        return (
                          <option key={m.id} value={m.id}>
                            {m.name} {posLabel ? `(${posLabel})` : ''}
                          </option>
                        );
                      })}
                    </select>
                  )}

                  {selectedEditChairpersonMember ? (
                    <div className="flex items-center gap-2.5 p-2 bg-indigo-50/70 rounded-xl border border-indigo-100 min-w-0">
                      <UserAvatar
                        name={selectedEditChairpersonMember.name}
                        avatarUrl={selectedEditChairpersonMember.avatar}
                        size="xs"
                        className="border border-indigo-200"
                      />
                      <div className="min-w-0">
                        <p className="text-xs font-extrabold text-slate-900 truncate">{selectedEditChairpersonMember.name}</p>
                        <p className="text-[11px] font-bold text-indigo-700 truncate">
                          {formatCouncilPosition(selectedEditChairpersonMember.council_position, selectedEditChairpersonMember.custom_position, t) || (
                            <span className="text-slate-400 font-normal">—</span>
                          )}
                        </p>
                      </div>
                    </div>
                  ) : editChairpersonName ? (
                    <div className="p-2 bg-white rounded-xl border border-slate-200 text-xs font-bold text-slate-700">
                      {editChairpersonName}
                    </div>
                  ) : null}
                </div>

                {/* Secretary Signatory */}
                <div className="bg-slate-50 p-3.5 rounded-xl border border-slate-200 space-y-2.5">
                  <label className="block font-bold text-slate-700 text-xs">{t('admin.secretarySignatoryName')}</label>
                  {councilMembers.length === 0 ? (
                    <input
                      type="text"
                      value={editSecretaryName}
                      onChange={(e) => setEditSecretaryName(e.target.value)}
                      placeholder={t('summaries.secretaryDefault')}
                      className="w-full p-2 bg-white border border-slate-300 rounded-xl text-xs font-bold"
                    />
                  ) : (
                    <select
                      value={editSecretaryMemberId}
                      onChange={(e) => handleSelectEditSecretaryMember(e.target.value)}
                      className="w-full p-2 bg-white border border-slate-300 rounded-xl text-xs font-bold text-slate-800 focus:outline-none focus:ring-2 focus:ring-indigo-600 cursor-pointer"
                    >
                      <option value="">{t('admin.selectMemberPlaceholder')}</option>
                      {councilMembers.map((m) => {
                        const posLabel = formatCouncilPosition(m.council_position, m.custom_position, t);
                        return (
                          <option key={m.id} value={m.id}>
                            {m.name} {posLabel ? `(${posLabel})` : ''}
                          </option>
                        );
                      })}
                    </select>
                  )}

                  {selectedEditSecretaryMember ? (
                    <div className="flex items-center gap-2.5 p-2 bg-indigo-50/70 rounded-xl border border-indigo-100 min-w-0">
                      <UserAvatar
                        name={selectedEditSecretaryMember.name}
                        avatarUrl={selectedEditSecretaryMember.avatar}
                        size="xs"
                        className="border border-indigo-200"
                      />
                      <div className="min-w-0">
                        <p className="text-xs font-extrabold text-slate-900 truncate">{selectedEditSecretaryMember.name}</p>
                        <p className="text-[11px] font-bold text-indigo-700 truncate">
                          {formatCouncilPosition(selectedEditSecretaryMember.council_position, selectedEditSecretaryMember.custom_position, t) || (
                            <span className="text-slate-400 font-normal">—</span>
                          )}
                        </p>
                      </div>
                    </div>
                  ) : editSecretaryName ? (
                    <div className="p-2 bg-white rounded-xl border border-slate-200 text-xs font-bold text-slate-700">
                      {editSecretaryName}
                    </div>
                  ) : null}
                </div>
              </div>

              {/* Decisions & Voting Management */}
              <div className="space-y-3 pt-3 border-t border-slate-200">
                <div className="flex items-center justify-between">
                  <span className="font-extrabold text-sm text-slate-900 flex items-center gap-1.5">
                    <Vote className="w-4 h-4 text-indigo-700" />
                    {t('summaries.editDecisionsTitle')}
                  </span>
                  <button
                    type="button"
                    onClick={handleAddDecision}
                    className="px-3 py-1.5 bg-indigo-50 hover:bg-indigo-100 text-indigo-900 rounded-lg font-bold text-xs flex items-center gap-1 border border-indigo-200 transition-colors cursor-pointer"
                  >
                    <Plus className="w-3.5 h-3.5" />
                    <span>{t('summaries.addDecisionBtn')}</span>
                  </button>
                </div>

                {editDecisions.length === 0 ? (
                  <p className="text-slate-500 text-xs italic bg-slate-50 p-3 rounded-xl border border-slate-200">
                    {t('summaries.noDecisionsDefined')}
                  </p>
                ) : (
                  <div className="space-y-3">
                    {editDecisions.map((dec, idx) => (
                      <div key={dec.id || idx} className="p-4 bg-slate-50 rounded-2xl border border-slate-300 space-y-3">
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-extrabold text-xs text-indigo-900">
                            {t('summaries.decisionSectionNum')} {idx + 1}
                          </span>
                          <button
                            type="button"
                            onClick={() => handleRemoveDecision(idx)}
                            className="p-1 text-rose-600 hover:bg-rose-50 rounded-lg transition-colors cursor-pointer"
                            title={t('summaries.deleteDecisionTooltip')}
                          >
                            <Trash2 className="w-4 h-4" />
                          </button>
                        </div>

                        <div>
                          <label className="block font-bold text-slate-700 mb-1">{t('summaries.decisionTopicLabel')}</label>
                          <input
                            type="text"
                            required
                            value={dec.topic}
                            onChange={(e) => handleUpdateDecisionField(idx, 'topic', e.target.value)}
                            placeholder={t('summaries.decisionTopicPlaceholder')}
                            className="w-full p-2 bg-white border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-600"
                          />
                        </div>

                        <div>
                          <label className="block font-bold text-slate-700 mb-1">{t('summaries.decisionDescriptionLabel')}</label>
                          <input
                            type="text"
                            value={dec.description || ''}
                            onChange={(e) => handleUpdateDecisionField(idx, 'description', e.target.value)}
                            placeholder={t('summaries.decisionDescriptionPlaceholder')}
                            className="w-full p-2 bg-white border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-600"
                          />
                        </div>

                        {/* Voting Toggle & Fields */}
                        <div className="p-3 bg-white rounded-xl border border-slate-200 space-y-2">
                          <label className="flex items-center gap-2 font-bold text-slate-800 cursor-pointer">
                            <input
                              type="checkbox"
                              checked={Boolean(dec.hasVote)}
                              onChange={(e) => handleUpdateDecisionField(idx, 'hasVote', e.target.checked)}
                              className="w-4 h-4 text-indigo-700 rounded border-slate-300 focus:ring-indigo-500"
                            />
                            <span>{t('summaries.hasVoteCheckbox')}</span>
                          </label>

                          {dec.hasVote && (
                            <div className="grid grid-cols-3 gap-2 pt-2 border-t border-slate-100">
                              <div>
                                <label className="block font-bold text-emerald-700 mb-0.5">{t('summaries.voteForShort')}</label>
                                <input
                                  type="number"
                                  min="0"
                                  value={dec.votesFor || 0}
                                  onChange={(e) => handleUpdateDecisionField(idx, 'votesFor', Number(e.target.value))}
                                  className="w-full p-2 bg-slate-50 border border-slate-300 rounded-lg"
                                />
                              </div>

                              <div>
                                <label className="block font-bold text-rose-700 mb-0.5">{t('summaries.voteAgainstShort')}</label>
                                <input
                                  type="number"
                                  min="0"
                                  value={dec.votesAgainst || 0}
                                  onChange={(e) => handleUpdateDecisionField(idx, 'votesAgainst', Number(e.target.value))}
                                  className="w-full p-2 bg-slate-50 border border-slate-300 rounded-lg"
                                />
                              </div>

                              <div>
                                <label className="block font-bold text-slate-600 mb-0.5">{t('summaries.voteAbstainShort')}</label>
                                <input
                                  type="number"
                                  min="0"
                                  value={dec.abstain || 0}
                                  onChange={(e) => handleUpdateDecisionField(idx, 'abstain', Number(e.target.value))}
                                  className="w-full p-2 bg-slate-50 border border-slate-300 rounded-lg"
                                />
                              </div>
                            </div>
                          )}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="flex items-center justify-end gap-2 pt-3 border-t border-slate-200">
                <button
                  type="button"
                  onClick={() => setEditingSummary(null)}
                  className="px-4 py-2 border border-slate-300 rounded-xl text-xs font-bold hover:bg-slate-50 transition-colors cursor-pointer"
                >
                  {t('btn.cancel')}
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 bg-indigo-900 hover:bg-indigo-950 text-white rounded-xl text-xs font-bold transition-colors shadow-sm cursor-pointer"
                >
                  {t('summaries.saveChangesBtn')}
                </button>
              </div>
            </form>
          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>

      {/* Direct Signing Modal */}
      <SignatureModal
        isOpen={sigModalOpen}
        title={signingRole === 'chairperson' ? t('summaries.sigModalChairperson') : t('summaries.sigModalSecretary')}
        signatoryName={signingTargetSummary ? (signingRole === 'chairperson' ? (signingTargetSummary.chairpersonName || t('summaries.chairpersonDefault')) : (signingTargetSummary.secretaryName || t('summaries.secretaryDefault'))) : ''}
        existingSignature={signingTargetSummary ? (signingRole === 'chairperson' ? signingTargetSummary.chairpersonSignature : signingTargetSummary.secretarySignature) : undefined}
        onSave={(dataUrl) => {
          if (!signingTargetSummary || !onUpdateSummary) return;
          const updated: PlenarySummary = {
            ...signingTargetSummary,
            chairpersonSignature: signingRole === 'chairperson' ? dataUrl : signingTargetSummary.chairpersonSignature,
            secretarySignature: signingRole === 'secretary' ? dataUrl : signingTargetSummary.secretarySignature
          };
          onUpdateSummary(updated);
        }}
        onClose={() => {
          setSigModalOpen(false);
          setSigningTargetSummary(null);
        }}
      />
    </div>
  );
};

