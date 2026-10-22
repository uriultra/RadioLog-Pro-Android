import React, { useState } from 'react';
import { CouncilMember, Meeting, AttendanceRecord } from '../types';
import { useLanguage } from '../i18n/LanguageContext';
import { canAccessSecretaryAgent } from '../lib/secretaryAgentAccess';
import { SecretaryAttendanceMonitoring } from './SecretaryAttendanceMonitoring';
import {
  secretaryAgentService,
  SecretaryImprovementResult,
  formatProtocolDraftToPlainText,
  copyToClipboard
} from '../services/secretaryAgentService';
import {
  Bot,
  Sparkles,
  FileText,
  AlertCircle,
  AlertTriangle,
  ShieldAlert,
  CheckCircle2,
  Info,
  Trash2,
  Lightbulb,
  Scale,
  ArrowRight,
  Copy,
  Check,
  HelpCircle,
  ListOrdered,
  Calendar,
  Loader2,
  RefreshCw,
  FileCheck2,
  BookOpen,
  Users
} from 'lucide-react';

interface SecretaryAgentViewProps {
  currentUser: CouncilMember;
  onNavigateBack?: () => void;
  meetings?: Meeting[];
  attendanceRecords?: AttendanceRecord[];
  councilMembers?: CouncilMember[];
  isAttendanceLoading?: boolean;
}

export const SecretaryAgentView: React.FC<SecretaryAgentViewProps> = ({
  currentUser,
  onNavigateBack,
  meetings = [],
  attendanceRecords = [],
  councilMembers = [],
  isAttendanceLoading = false
}) => {
  const { t, language } = useLanguage();
  const [workspaceTab, setWorkspaceTab] = useState<'attendance' | 'protocol'>('attendance');
  const [meetingTitle, setMeetingTitle] = useState('');
  const [meetingDate, setMeetingDate] = useState(new Date().toISOString().split('T')[0]);
  const [rawText, setRawText] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [results, setResults] = useState<SecretaryImprovementResult | null>(null);
  const [copiedSection, setCopiedSection] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<'improved' | 'issues' | 'protocol' | 'suggestions'>('improved');

  // Strict access guard
  const isAuthorized = canAccessSecretaryAgent(currentUser);

  if (!isAuthorized) {
    return (
      <div className="bg-white rounded-2xl border border-red-200/80 p-8 text-center shadow-xs max-w-xl mx-auto my-12" dir="rtl">
        <div className="w-14 h-14 rounded-2xl bg-red-50 text-red-600 flex items-center justify-center mx-auto mb-4 border border-red-100">
          <ShieldAlert className="w-7 h-7" />
        </div>
        <h2 className="text-xl font-bold text-slate-900 mb-2">
          {t('agent.unauthorizedTitle')}
        </h2>
        <p className="text-sm text-slate-600 mb-6 leading-relaxed">
          {t('agent.unauthorizedDesc')}
        </p>
        {onNavigateBack && (
          <button
            type="button"
            onClick={onNavigateBack}
            className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-slate-900 text-white font-bold text-sm hover:bg-slate-800 transition-colors"
          >
            <ArrowRight className="w-4 h-4" />
            {t('btn.back')}
          </button>
        )}
      </div>
    );
  }

  // Word and character count calculation
  const charCount = rawText.length;
  const wordCount = rawText.trim() ? rawText.trim().split(/\s+/).length : 0;

  const handleAnalyze = async () => {
    if (!rawText.trim()) {
      setErrorMessage(t('agent.errEmpty'));
      return;
    }

    setIsLoading(true);
    setErrorMessage(null);

    try {
      const response = await secretaryAgentService.analyzeSummary({
        userEmail: currentUser.email,
        rawSummary: rawText,
        meetingTitle: meetingTitle.trim() || undefined,
        meetingDate: meetingDate || undefined,
        language: language === 'ar' ? 'ar' : 'he'
      });

      setResults(response);
      setActiveTab('improved');
    } catch (err: any) {
      console.error('Error analyzing meeting summary:', err);
      setErrorMessage(err.message || t('agent.errFailed'));
    } finally {
      setIsLoading(false);
    }
  };

  const handleCopy = async (textToCopy: string, sectionId: string) => {
    const success = await copyToClipboard(textToCopy);
    if (success) {
      setCopiedSection(sectionId);
      setTimeout(() => {
        setCopiedSection(null);
      }, 2000);
    }
  };

  const handleCopyProtocol = async () => {
    if (!results?.protocolDraft) return;
    const plainText = formatProtocolDraftToPlainText(
      results.protocolDraft,
      language === 'ar' ? 'ar' : 'he'
    );
    await handleCopy(plainText, 'protocol');
  };

  return (
    <div className="space-y-6 pb-12" dir="rtl">
      {/* Header Banner */}
      <div className="bg-gradient-to-br from-indigo-900 via-blue-900 to-slate-900 rounded-3xl p-6 sm:p-8 text-white shadow-md relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-blue-500/10 rounded-full blur-3xl pointer-events-none" />
        <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-6">
          <div className="flex items-start gap-4">
            <div className="w-12 h-12 sm:w-14 sm:h-14 rounded-2xl bg-white/10 backdrop-blur-md border border-white/20 flex items-center justify-center shrink-0 text-blue-200 shadow-inner">
              <Bot className="w-6 h-6 sm:w-8 sm:h-8" />
            </div>
            <div>
              <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-blue-400/20 border border-blue-300/30 text-blue-200 text-xs font-bold mb-2">
                <Sparkles className="w-3.5 h-3.5" />
                <span>{t('nav.secretaryAgentBadge')}</span>
              </div>
              <h1 className="text-2xl sm:text-3xl font-extrabold text-white tracking-tight">
                {t('agent.title')}
              </h1>
              <p className="text-sm sm:text-base text-blue-100/90 mt-1 max-w-2xl leading-relaxed">
                {t('agent.subtitle')}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-white/10 border border-white/15 text-xs text-blue-100 font-medium">
              <Scale className="w-4 h-4 text-emerald-400" />
              <span>דיוק מבוסס מקור בלבד</span>
            </span>
          </div>
        </div>
      </div>

      {/* Primary Workspace Navigation Tabs */}
      <div className="flex items-center gap-2 p-1.5 bg-slate-200/80 rounded-2xl w-fit">
        <button
          type="button"
          onClick={() => setWorkspaceTab('attendance')}
          className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition-all ${
            workspaceTab === 'attendance'
              ? 'bg-white text-blue-700 shadow-sm'
              : 'text-slate-600 hover:text-slate-900'
          }`}
        >
          <Users className="w-4 h-4" />
          <span>{t('agent.tabAttendanceMonitoring')}</span>
        </button>

        <button
          type="button"
          onClick={() => setWorkspaceTab('protocol')}
          className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition-all ${
            workspaceTab === 'protocol'
              ? 'bg-white text-blue-700 shadow-sm'
              : 'text-slate-600 hover:text-slate-900'
          }`}
        >
          <FileText className="w-4 h-4" />
          <span>{t('agent.tabProtocolEditor')}</span>
        </button>
      </div>

      {workspaceTab === 'attendance' ? (
        <SecretaryAttendanceMonitoring
          meetings={meetings}
          attendanceRecords={attendanceRecords}
          councilMembers={councilMembers}
          isAttendanceLoading={isAttendanceLoading}
        />
      ) : (
        /* Main Grid: Input Column + Results/Guidance Column */
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        
        {/* Left Column: Input Form */}
        <div className="lg:col-span-5 space-y-4">
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 sm:p-6 space-y-4">
            <div className="flex items-center justify-between gap-4 border-b border-slate-100 pb-3">
              <div className="flex items-center gap-2">
                <FileText className="w-5 h-5 text-blue-600" />
                <h2 className="font-bold text-slate-900 text-base">
                  {t('agent.rawInputTitle')}
                </h2>
              </div>
              
              {rawText && (
                <button
                  type="button"
                  onClick={() => {
                    setRawText('');
                    setErrorMessage(null);
                  }}
                  className="inline-flex items-center gap-1.5 text-xs text-slate-500 hover:text-red-600 transition-colors px-2 py-1 rounded-lg hover:bg-slate-100"
                  title={t('agent.clearInput')}
                >
                  <Trash2 className="w-3.5 h-3.5" />
                  <span>{t('agent.clearInput')}</span>
                </button>
              )}
            </div>

            {/* Optional Metadata: Meeting Title & Date */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-bold text-slate-700 mb-1">
                  כותרת / מזהה הישיבה
                </label>
                <input
                  type="text"
                  value={meetingTitle}
                  onChange={(e) => setMeetingTitle(e.target.value)}
                  placeholder="לדוגמה: ישיבת מליאה מס' 14"
                  className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:border-blue-600 focus:ring-2 focus:ring-blue-100 outline-none text-slate-800 placeholder-slate-400"
                />
              </div>

              <div>
                <label className="block text-xs font-bold text-slate-700 mb-1">
                  תאריך הישיבה
                </label>
                <div className="relative">
                  <input
                    type="date"
                    value={meetingDate}
                    onChange={(e) => setMeetingDate(e.target.value)}
                    className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:border-blue-600 focus:ring-2 focus:ring-blue-100 outline-none text-slate-800"
                  />
                </div>
              </div>
            </div>

            {/* Textarea */}
            <div>
              <label className="block text-xs font-bold text-slate-700 mb-1">
                טקסט הסיכום הגולמי *
              </label>
              <textarea
                value={rawText}
                onChange={(e) => {
                  setRawText(e.target.value);
                  if (errorMessage) setErrorMessage(null);
                }}
                placeholder={t('agent.rawInputPlaceholder')}
                rows={11}
                className="w-full p-3.5 rounded-xl border border-slate-200 focus:border-blue-600 focus:ring-2 focus:ring-blue-100 outline-none text-xs sm:text-sm text-slate-800 placeholder-slate-400 transition-all resize-y leading-relaxed"
              />
            </div>

            {/* Word & Char Counters */}
            <div className="flex items-center justify-between text-xs text-slate-500 pt-1 border-t border-slate-100">
              <div className="flex items-center gap-3">
                <span>
                  <strong className="font-bold text-slate-700">{wordCount}</strong> {t('agent.wordCount')}
                </span>
                <span>•</span>
                <span>
                  <strong className="font-bold text-slate-700">{charCount}</strong> {t('agent.charCount')}
                </span>
              </div>

              {results && (
                <span className="text-[11px] text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded-md font-medium border border-emerald-200">
                  נותח בהצלחה
                </span>
              )}
            </div>

            {/* Error Message */}
            {errorMessage && (
              <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-red-800 text-xs flex items-start gap-2">
                <AlertCircle className="w-4 h-4 text-red-600 shrink-0 mt-0.5" />
                <span>{errorMessage}</span>
              </div>
            )}

            {/* Action Button */}
            <button
              type="button"
              onClick={handleAnalyze}
              disabled={isLoading || !rawText.trim()}
              className={`w-full inline-flex items-center justify-center gap-2 px-6 py-3 rounded-xl font-bold text-sm transition-all shadow-sm ${
                isLoading || !rawText.trim()
                  ? 'bg-slate-200 text-slate-400 cursor-not-allowed border border-slate-300/60'
                  : 'bg-blue-600 hover:bg-blue-700 active:bg-blue-800 text-white cursor-pointer shadow-blue-500/20 hover:shadow-md'
              }`}
              title={t('agent.analyzeBtnTooltip')}
            >
              {isLoading ? (
                <>
                  <Loader2 className="w-4 h-4 animate-spin text-white" />
                  <span>{t('agent.analyzing')}</span>
                </>
              ) : (
                <>
                  <Sparkles className="w-4 h-4" />
                  <span>{results ? t('agent.reAnalyze') : t('agent.analyzeBtn')}</span>
                </>
              )}
            </button>
          </div>

          {/* Capabilities Card */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 space-y-3">
            <div className="flex items-center gap-2 border-b border-slate-100 pb-2.5">
              <Lightbulb className="w-4 h-4 text-amber-500" />
              <h3 className="font-bold text-slate-900 text-xs sm:text-sm">
                {t('agent.featuresTitle')}
              </h3>
            </div>

            <ul className="space-y-2 text-xs text-slate-700">
              <li className="flex items-start gap-2">
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 shrink-0 mt-0.5" />
                <span>{t('agent.feature1')}</span>
              </li>
              <li className="flex items-start gap-2">
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 shrink-0 mt-0.5" />
                <span>{t('agent.feature2')}</span>
              </li>
              <li className="flex items-start gap-2">
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 shrink-0 mt-0.5" />
                <span>{t('agent.feature3')}</span>
              </li>
              <li className="flex items-start gap-2">
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 shrink-0 mt-0.5" />
                <span>{t('agent.feature4')}</span>
              </li>
            </ul>
          </div>
        </div>

        {/* Right Column: Analysis Results or Initial Guidance */}
        <div className="lg:col-span-7 space-y-4">
          
          {!results && !isLoading && (
            <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-8 text-center space-y-4 min-h-[440px] flex flex-col items-center justify-center">
              <div className="w-16 h-16 rounded-3xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center mx-auto shadow-xs">
                <Bot className="w-8 h-8" />
              </div>
              <div className="max-w-md mx-auto space-y-2">
                <h3 className="text-lg font-bold text-slate-900">
                  {t('agent.emptyStateTitle')}
                </h3>
                <p className="text-xs sm:text-sm text-slate-600 leading-relaxed">
                  {t('agent.emptyStateDesc')}
                </p>
              </div>

              <div className="pt-4 grid grid-cols-1 sm:grid-cols-2 gap-3 w-full max-w-lg text-right">
                <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-200/70 text-xs">
                  <span className="font-bold text-slate-800 block mb-1">✍️ שדרוג לשוני וסדר יום</span>
                  <span className="text-slate-500">עריכה מקצועית המותאמת לנוסח מליאת נוער.</span>
                </div>
                <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-200/70 text-xs">
                  <span className="font-bold text-slate-800 block mb-1">🔍 איתור סתירות וחסרים</span>
                  <span className="text-slate-500">סריקה לאיתור תוצאות הצבעה חסרות או החלטות פתוחות.</span>
                </div>
              </div>
            </div>
          )}

          {isLoading && (
            <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-12 text-center space-y-4 min-h-[440px] flex flex-col items-center justify-center">
              <div className="w-14 h-14 rounded-2xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center mx-auto">
                <Loader2 className="w-7 h-7 animate-spin text-blue-600" />
              </div>
              <div>
                <h3 className="text-base font-bold text-slate-900 mb-1">
                  {t('agent.analyzing')}
                </h3>
                <p className="text-xs text-slate-500 max-w-sm mx-auto">
                  סורק עובדות, מזהה סתירות, בודק מניין הצבעות ומפיק טיוטה רשמית...
                </p>
              </div>
            </div>
          )}

          {results && !isLoading && (
            <div className="space-y-4">
              
              {/* Fallback indicator notice if applicable */}
              {results.isFallback && (
                <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 flex items-start gap-2.5 text-amber-900 text-xs">
                  <Info className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
                  <div>
                    <span className="font-bold block mb-0.5">{t('agent.fallbackBadge')}</span>
                    <span className="text-amber-800">{t('agent.fallbackNotice')}</span>
                  </div>
                </div>
              )}

              {/* Navigation Tabs for Results */}
              <div className="bg-white rounded-2xl border border-slate-200/80 p-1.5 shadow-xs flex items-center gap-1 overflow-x-auto">
                <button
                  type="button"
                  onClick={() => setActiveTab('improved')}
                  className={`flex-1 min-w-[120px] py-2.5 px-3 rounded-xl text-xs font-bold transition-all flex items-center justify-center gap-1.5 ${
                    activeTab === 'improved'
                      ? 'bg-blue-600 text-white shadow-xs'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`}
                >
                  <FileText className="w-3.5 h-3.5" />
                  <span>סיכום משופר</span>
                </button>

                <button
                  type="button"
                  onClick={() => setActiveTab('issues')}
                  className={`flex-1 min-w-[120px] py-2.5 px-3 rounded-xl text-xs font-bold transition-all flex items-center justify-center gap-1.5 ${
                    activeTab === 'issues'
                      ? 'bg-blue-600 text-white shadow-xs'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`}
                >
                  <AlertCircle className="w-3.5 h-3.5" />
                  <span>בדיקות וסוגיות</span>
                  {results.consistencyIssues.length > 0 && (
                    <span className={`px-1.5 py-0.2 rounded-full text-[10px] font-extrabold ${
                      activeTab === 'issues' ? 'bg-white text-blue-700' : 'bg-red-100 text-red-700'
                    }`}>
                      {results.consistencyIssues.length}
                    </span>
                  )}
                </button>

                <button
                  type="button"
                  onClick={() => setActiveTab('protocol')}
                  className={`flex-1 min-w-[120px] py-2.5 px-3 rounded-xl text-xs font-bold transition-all flex items-center justify-center gap-1.5 ${
                    activeTab === 'protocol'
                      ? 'bg-blue-600 text-white shadow-xs'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`}
                >
                  <FileCheck2 className="w-3.5 h-3.5" />
                  <span>טיוטת פרוטוקול</span>
                </button>

                <button
                  type="button"
                  onClick={() => setActiveTab('suggestions')}
                  className={`flex-1 min-w-[120px] py-2.5 px-3 rounded-xl text-xs font-bold transition-all flex items-center justify-center gap-1.5 ${
                    activeTab === 'suggestions'
                      ? 'bg-blue-600 text-white shadow-xs'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`}
                >
                  <HelpCircle className="w-3.5 h-3.5" />
                  <span>שאלות והצעות</span>
                  {results.clarificationQuestions && results.clarificationQuestions.length > 0 && (
                    <span className={`px-1.5 py-0.2 rounded-full text-[10px] font-extrabold ${
                      activeTab === 'suggestions' ? 'bg-white text-blue-700' : 'bg-amber-100 text-amber-800'
                    }`}>
                      {results.clarificationQuestions.length}
                    </span>
                  )}
                </button>
              </div>

              {/* TAB 1: Improved Summary */}
              {activeTab === 'improved' && (
                <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 sm:p-6 space-y-5">
                  <div className="flex items-center justify-between gap-4 border-b border-slate-100 pb-3">
                    <div>
                      <h3 className="font-bold text-slate-900 text-base">
                        {t('agent.improvedSummaryTitle')}
                      </h3>
                      <p className="text-xs text-slate-500 mt-0.5">
                        {t('agent.improvedSummaryDesc')}
                      </p>
                    </div>

                    <button
                      type="button"
                      onClick={() => handleCopy(results.improvedSummary, 'improved')}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-blue-50 text-blue-700 hover:bg-blue-100 font-bold text-xs transition-colors border border-blue-200/60"
                    >
                      {copiedSection === 'improved' ? (
                        <>
                          <Check className="w-3.5 h-3.5 text-emerald-600" />
                          <span className="text-emerald-700">{t('agent.copied')}</span>
                        </>
                      ) : (
                        <>
                          <Copy className="w-3.5 h-3.5" />
                          <span>{t('agent.copyImproved')}</span>
                        </>
                      )}
                    </button>
                  </div>

                  {/* Improved Content Box */}
                  <div className="p-4 rounded-xl bg-slate-50/80 border border-slate-200/90 text-sm text-slate-800 leading-relaxed whitespace-pre-line font-normal">
                    {results.improvedSummary}
                  </div>

                  {/* Grammar and Clarity Notes */}
                  {results.grammarAndClarityNotes && results.grammarAndClarityNotes.length > 0 && (
                    <div className="space-y-2 pt-2">
                      <span className="text-xs font-bold text-slate-700 flex items-center gap-1.5">
                        <Sparkles className="w-3.5 h-3.5 text-blue-600" />
                        דגשי שדרוג ועריכה:
                      </span>
                      <ul className="space-y-1 text-xs text-slate-600">
                        {results.grammarAndClarityNotes.map((note, idx) => (
                          <li key={idx} className="flex items-start gap-2">
                            <span className="text-blue-500 font-bold">•</span>
                            <span>{note}</span>
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}
                </div>
              )}

              {/* TAB 2: Consistency Issues & Gaps */}
              {activeTab === 'issues' && (
                <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 sm:p-6 space-y-4">
                  <div className="border-b border-slate-100 pb-3">
                    <h3 className="font-bold text-slate-900 text-base">
                      {t('agent.issuesTitle')}
                    </h3>
                    <p className="text-xs text-slate-500 mt-0.5">
                      {t('agent.issuesDesc')}
                    </p>
                  </div>

                  {results.consistencyIssues.length === 0 ? (
                    <div className="p-6 rounded-xl bg-emerald-50/70 border border-emerald-200/80 text-center space-y-2 text-emerald-900">
                      <CheckCircle2 className="w-8 h-8 text-emerald-600 mx-auto" />
                      <p className="text-sm font-bold">{t('agent.noIssues')}</p>
                      <p className="text-xs text-emerald-700">
                        לא זוהו סתירות לוגיות, חוסר בתוצאות הצבעה או נתונים פגומים בטקסט.
                      </p>
                    </div>
                  ) : (
                    <div className="space-y-3">
                      {results.consistencyIssues.map((issue) => {
                        const isHigh = issue.severity === 'high';
                        const isMedium = issue.severity === 'medium';

                        return (
                          <div
                            key={issue.id}
                            className={`p-4 rounded-xl border space-y-2 ${
                              isHigh
                                ? 'bg-red-50/70 border-red-200 text-red-950'
                                : isMedium
                                ? 'bg-amber-50/70 border-amber-200 text-amber-950'
                                : 'bg-slate-50 border-slate-200 text-slate-900'
                            }`}
                          >
                            <div className="flex items-start justify-between gap-3">
                              <div className="flex items-center gap-2">
                                {isHigh ? (
                                  <AlertCircle className="w-4 h-4 text-red-600 shrink-0" />
                                ) : (
                                  <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0" />
                                )}
                                <h4 className="font-bold text-xs sm:text-sm">
                                  {issue.title}
                                </h4>
                              </div>

                              <span
                                className={`px-2 py-0.5 rounded-md text-[10px] font-bold shrink-0 ${
                                  isHigh
                                    ? 'bg-red-200/80 text-red-900'
                                    : isMedium
                                    ? 'bg-amber-200/80 text-amber-900'
                                    : 'bg-slate-200 text-slate-800'
                                }`}
                              >
                                {isHigh
                                  ? t('agent.severityHigh')
                                  : isMedium
                                  ? t('agent.severityMedium')
                                  : t('agent.severityLow')}
                              </span>
                            </div>

                            <p className="text-xs leading-relaxed opacity-90">
                              {issue.description}
                            </p>

                            {issue.suggestion && (
                              <div className="pt-1.5 mt-1 border-t border-black/5 text-xs flex items-start gap-1.5 font-medium">
                                <span className="font-bold opacity-75">המלצה לתיקון:</span>
                                <span>{issue.suggestion}</span>
                              </div>
                            )}

                            {issue.sourceFragment && (
                              <div className="p-2 rounded-md bg-black/5 text-[11px] font-mono text-slate-700">
                                ״{issue.sourceFragment}״
                              </div>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              )}

              {/* TAB 3: Protocol Draft */}
              {activeTab === 'protocol' && results.protocolDraft && (
                <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 sm:p-6 space-y-5">
                  <div className="flex items-center justify-between gap-4 border-b border-slate-100 pb-3">
                    <div>
                      <h3 className="font-bold text-slate-900 text-base">
                        {t('agent.protocolDraftTitle')}
                      </h3>
                      <p className="text-xs text-slate-500 mt-0.5">
                        {t('agent.protocolDraftDesc')}
                      </p>
                    </div>

                    <button
                      type="button"
                      onClick={handleCopyProtocol}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-blue-50 text-blue-700 hover:bg-blue-100 font-bold text-xs transition-colors border border-blue-200/60"
                    >
                      {copiedSection === 'protocol' ? (
                        <>
                          <Check className="w-3.5 h-3.5 text-emerald-600" />
                          <span className="text-emerald-700">{t('agent.copied')}</span>
                        </>
                      ) : (
                        <>
                          <Copy className="w-3.5 h-3.5" />
                          <span>{t('agent.copyProtocol')}</span>
                        </>
                      )}
                    </button>
                  </div>

                  {/* Visual Protocol Document Card */}
                  <div className="p-5 rounded-xl bg-slate-50 border border-slate-200 space-y-4 text-xs sm:text-sm text-slate-800">
                    
                    {/* Header Details */}
                    <div className="border-b border-slate-200 pb-3 space-y-1">
                      <div className="text-base font-bold text-blue-900">
                        {results.protocolDraft.meetingTitle || (language === 'ar' ? 'محضر الجلسة العامة' : 'פרוטוקול ישיבת מליאה')}
                      </div>
                      <div className="flex flex-wrap gap-4 text-xs text-slate-500">
                        {results.protocolDraft.meetingDate && (
                          <span className="flex items-center gap-1">
                            <Calendar className="w-3.5 h-3.5 text-slate-400" />
                            <span>{results.protocolDraft.meetingDate}</span>
                          </span>
                        )}
                        {results.protocolDraft.sessionNumber && (
                          <span>מספר ישיבה: {results.protocolDraft.sessionNumber}</span>
                        )}
                      </div>
                    </div>

                    {/* Opening Remarks */}
                    {results.protocolDraft.openingRemarks && (
                      <div className="space-y-1">
                        <span className="font-bold text-slate-900 block text-xs">
                          {t('agent.protoDiscussion')} / דברי פתיחה:
                        </span>
                        <p className="text-xs leading-relaxed text-slate-700 bg-white p-3 rounded-lg border border-slate-200/60">
                          {results.protocolDraft.openingRemarks}
                        </p>
                      </div>
                    )}

                    {/* Topics Discussed */}
                    {results.protocolDraft.topicsDiscussed && results.protocolDraft.topicsDiscussed.length > 0 && (
                      <div className="space-y-2">
                        <span className="font-bold text-slate-900 block text-xs">
                          {t('agent.protoAgenda')}:
                        </span>
                        <div className="space-y-2">
                          {results.protocolDraft.topicsDiscussed.map((topic, i) => (
                            <div key={i} className="bg-white p-3 rounded-lg border border-slate-200/60 space-y-1">
                              <span className="font-bold text-xs text-blue-950 block">
                                {i + 1}. {topic.topic}
                              </span>
                              <p className="text-xs text-slate-600 leading-relaxed">
                                {topic.summary}
                              </p>
                            </div>
                          ))}
                        </div>
                      </div>
                    )}

                    {/* Decisions & Votes */}
                    {results.protocolDraft.decisions && results.protocolDraft.decisions.length > 0 && (
                      <div className="space-y-2">
                        <span className="font-bold text-slate-900 block text-xs">
                          {t('agent.protoDecisions')} ו{t('agent.protoVoting')}:
                        </span>
                        <div className="space-y-2">
                          {results.protocolDraft.decisions.map((dec, i) => (
                            <div key={dec.id || i} className="bg-white p-3 rounded-lg border border-slate-200/60 space-y-2">
                              <div className="flex items-start justify-between gap-2">
                                <span className="font-bold text-xs text-slate-900">
                                  {i + 1}. {dec.topic}
                                </span>
                                {dec.passed !== undefined && (
                                  <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                                    dec.passed ? 'bg-emerald-100 text-emerald-800' : 'bg-red-100 text-red-800'
                                  }`}>
                                    {dec.passed ? 'אושר' : 'נדחה'}
                                  </span>
                                )}
                              </div>
                              <p className="text-xs text-slate-700 leading-relaxed">
                                {dec.description}
                              </p>
                              {dec.hasVote && (
                                <div className="text-[11px] text-slate-500 bg-slate-50 p-2 rounded border border-slate-200/60 flex items-center gap-3">
                                  <span>בעד: <strong>{dec.votesFor ?? '-'}</strong></span>
                                  <span>•</span>
                                  <span>נגד: <strong>{dec.votesAgainst ?? '-'}</strong></span>
                                  <span>•</span>
                                  <span>נמנעים: <strong>{dec.votesAbstain ?? '-'}</strong></span>
                                </div>
                              )}
                            </div>
                          ))}
                        </div>
                      </div>
                    )}

                    {/* Next Steps */}
                    {results.protocolDraft.nextSteps && results.protocolDraft.nextSteps.length > 0 && (
                      <div className="space-y-1.5">
                        <span className="font-bold text-slate-900 block text-xs">
                          {t('agent.protoNotes')}:
                        </span>
                        <ul className="space-y-1 text-xs text-slate-700 bg-white p-3 rounded-lg border border-slate-200/60">
                          {results.protocolDraft.nextSteps.map((step, i) => (
                            <li key={i} className="flex items-start gap-2">
                              <span className="text-blue-500 font-bold">•</span>
                              <span>{step}</span>
                            </li>
                          ))}
                        </ul>
                      </div>
                    )}

                    {/* Concluding Notes */}
                    {results.protocolDraft.concludingNotes && (
                      <div className="space-y-1">
                        <span className="font-bold text-slate-900 block text-xs">
                          הערות סיום:
                        </span>
                        <p className="text-xs text-slate-600 bg-white p-3 rounded-lg border border-slate-200/60">
                          {results.protocolDraft.concludingNotes}
                        </p>
                      </div>
                    )}

                  </div>
                </div>
              )}

              {/* TAB 4: Clarification Questions & Suggestions */}
              {activeTab === 'suggestions' && (
                <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-5 sm:p-6 space-y-6">
                  
                  {/* Clarification Questions */}
                  <div className="space-y-3">
                    <div className="border-b border-slate-100 pb-2.5">
                      <div className="flex items-center gap-2">
                        <HelpCircle className="w-4 h-4 text-blue-600" />
                        <h3 className="font-bold text-slate-900 text-sm">
                          {t('agent.clarificationTitle')}
                        </h3>
                      </div>
                      <p className="text-xs text-slate-500 mt-0.5">
                        {t('agent.clarificationDesc')}
                      </p>
                    </div>

                    {(!results.clarificationQuestions || results.clarificationQuestions.length === 0) ? (
                      <div className="p-4 rounded-xl bg-slate-50 text-center text-xs text-slate-500">
                        אין שאלות הבהרה פתוחות עבור סיכום זה.
                      </div>
                    ) : (
                      <div className="space-y-2">
                        {results.clarificationQuestions.map((q, idx) => (
                          <div key={idx} className="p-3 rounded-xl bg-blue-50/60 border border-blue-100 flex items-start gap-2.5 text-xs text-blue-950">
                            <span className="w-5 h-5 rounded-full bg-blue-200/70 text-blue-800 font-bold flex items-center justify-center shrink-0 text-[11px]">
                              {idx + 1}
                            </span>
                            <span className="leading-relaxed mt-0.5">{q}</span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>

                  {/* General Suggestions */}
                  {results.suggestions && results.suggestions.length > 0 && (
                    <div className="space-y-3 pt-2">
                      <div className="border-b border-slate-100 pb-2.5">
                        <div className="flex items-center gap-2">
                          <Lightbulb className="w-4 h-4 text-amber-500" />
                          <h3 className="font-bold text-slate-900 text-sm">
                            {t('agent.suggestionsTitle')}
                          </h3>
                        </div>
                      </div>

                      <div className="space-y-2">
                        {results.suggestions.map((sug) => (
                          <div key={sug.id} className="p-3 rounded-xl bg-slate-50 border border-slate-200/80 space-y-1 text-xs text-slate-800">
                            <p className="leading-relaxed">{sug.text}</p>
                            {sug.question && (
                              <p className="text-[11px] text-blue-700 font-medium pt-1 border-t border-slate-200/60">
                                שאלה מנחה: {sug.question}
                              </p>
                            )}
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                </div>
              )}

            </div>
          )}

        </div>

      </div>
      )}
    </div>
  );
};

