/**
 * Service for the Digital Secretary Agent ("סגן/ית המזכ״ל" / "مساعد/ة الأمين العام").
 * 
 * STEP 3: Complete AI integration via server-side Gemini endpoint.
 * Grounded in truth: Zero hallucination, strict adherence to user input.
 */

export type ConsistencyIssueType =
  | 'contradiction'
  | 'unclear_decision'
  | 'missing_info'
  | 'unexplained_role'
  | 'incomplete_topic'
  | 'vote_without_result'
  | 'decision_without_context';

export type IssueSeverity = 'low' | 'medium' | 'high';

export interface ConsistencyIssue {
  id: string;
  type: ConsistencyIssueType;
  title: string;
  description: string;
  suggestion?: string;
  severity: IssueSeverity;
  sourceFragment?: string;
}

export interface SecretarySuggestion {
  id: string;
  category: 'clarification' | 'structure' | 'missing_detail' | 'formatting';
  text: string;
  question?: string;
}

export interface ProtocolDecisionDraft {
  id: string;
  topic: string;
  description: string;
  passed?: boolean;
  hasVote?: boolean;
  votesFor?: number;
  votesAgainst?: number;
  votesAbstain?: number;
}

export interface ProtocolDraft {
  meetingTitle?: string;
  meetingDate?: string;
  sessionNumber?: string;
  openingRemarks?: string;
  topicsDiscussed: {
    topic: string;
    summary: string;
  }[];
  decisions: ProtocolDecisionDraft[];
  nextSteps?: string[];
  concludingNotes?: string;
}

export interface SecretaryAnalysisRequest {
  userEmail: string;
  rawSummary: string;
  meetingTitle?: string;
  meetingDate?: string;
  language?: 'he' | 'ar';
}

export interface SecretaryImprovementResult {
  improvedSummary: string;
  grammarAndClarityNotes: string[];
  consistencyIssues: ConsistencyIssue[];
  suggestions: SecretarySuggestion[];
  clarificationQuestions: string[];
  protocolDraft?: ProtocolDraft;
  analyzedAt: string;
  isFallback?: boolean;
}

export interface ISecretaryAgentService {
  analyzeSummary(request: SecretaryAnalysisRequest): Promise<SecretaryImprovementResult>;
}

class SecretaryAgentService implements ISecretaryAgentService {
  /**
   * Analyzes raw meeting summary via the server-side AI endpoint.
   */
  async analyzeSummary(request: SecretaryAnalysisRequest): Promise<SecretaryImprovementResult> {
    if (!request.rawSummary || !request.rawSummary.trim()) {
      throw new Error('Raw summary text is required for analysis');
    }

    const response = await fetch('/api/secretary-agent/analyze', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        userEmail: request.userEmail,
        rawSummary: request.rawSummary.trim(),
        meetingTitle: request.meetingTitle,
        meetingDate: request.meetingDate,
        language: request.language || 'he'
      })
    });

    if (!response.ok) {
      let errorMessage = 'Failed to analyze summary';
      try {
        const errorData = await response.json();
        if (errorData?.error) {
          errorMessage = errorData.error;
        }
      } catch {
        // ignore parse error
      }
      throw new Error(errorMessage);
    }

    const result = await response.json();
    if (!result?.success || !result?.data) {
      throw new Error(result?.error || 'Invalid response structure from Secretary Agent');
    }

    return {
      ...result.data,
      isFallback: Boolean(result.isFallback)
    };
  }
}

export const secretaryAgentService = new SecretaryAgentService();

/**
 * Formats a ProtocolDraft object into formatted human-readable plain text for clipboard copying.
 */
export function formatProtocolDraftToPlainText(
  draft: ProtocolDraft | undefined,
  language: 'he' | 'ar' = 'he'
): string {
  if (!draft) return '';
  const isHebrew = language !== 'ar';

  const lines: string[] = [];
  const title = draft.meetingTitle || (isHebrew ? 'פרוטוקול ישיבת מליאה' : 'محضر الجلسة العامة');
  lines.push(`=== ${title} ===`);
  if (draft.meetingDate) {
    lines.push(`${isHebrew ? 'תאריך:' : 'التاريخ:'} ${draft.meetingDate}`);
  }
  if (draft.sessionNumber) {
    lines.push(`${isHebrew ? 'מספר ישיבה:' : 'رقم الجلسة:'} ${draft.sessionNumber}`);
  }
  lines.push('');

  if (draft.openingRemarks) {
    lines.push(isHebrew ? '--- דברי פתיחה ---' : '--- كلمة الافتتاح ---');
    lines.push(draft.openingRemarks);
    lines.push('');
  }

  if (draft.topicsDiscussed && draft.topicsDiscussed.length > 0) {
    lines.push(isHebrew ? '--- מהלך הדיון ונושאים מרכזיים ---' : '--- مجريات النقاش والمواضيع الرئيسية ---');
    draft.topicsDiscussed.forEach((t, i) => {
      lines.push(`${i + 1}. ${t.topic}`);
      lines.push(`   ${t.summary}`);
      lines.push('');
    });
  }

  if (draft.decisions && draft.decisions.length > 0) {
    lines.push(isHebrew ? '--- החלטות והצבעות ---' : '--- القرارات والتصويت ---');
    draft.decisions.forEach((d, i) => {
      let decLine = `${i + 1}. [${d.topic}] ${d.description}`;
      if (d.hasVote) {
        const votesInfo = [
          d.votesFor !== undefined ? `${isHebrew ? 'בעד' : 'مع'}: ${d.votesFor}` : null,
          d.votesAgainst !== undefined ? `${isHebrew ? 'נגד' : 'ضد'}: ${d.votesAgainst}` : null,
          d.votesAbstain !== undefined ? `${isHebrew ? 'נמנעים' : 'ممتنع'}: ${d.votesAbstain}` : null
        ].filter(Boolean).join(' | ');
        decLine += ` (${votesInfo})`;
      }
      lines.push(decLine);
    });
    lines.push('');
  }

  if (draft.nextSteps && draft.nextSteps.length > 0) {
    lines.push(isHebrew ? '--- משימות ונושאים להמשך ---' : '--- المهام والمتابعة ---');
    draft.nextSteps.forEach((s) => {
      lines.push(`• ${s}`);
    });
    lines.push('');
  }

  if (draft.concludingNotes) {
    lines.push(isHebrew ? '--- הערות סיום ---' : '--- ملاحظات ختامية ---');
    lines.push(draft.concludingNotes);
    lines.push('');
  }

  return lines.join('\n').trim();
}

/**
 * Safely copies text to the user's clipboard.
 */
export async function copyToClipboard(text: string): Promise<boolean> {
  if (!text) return false;
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(text);
      return true;
    }
  } catch (err) {
    console.warn('navigator.clipboard failed, attempting execCommand fallback:', err);
  }

  try {
    const textarea = document.createElement('textarea');
    textarea.value = text;
    textarea.style.position = 'fixed';
    textarea.style.left = '-9999px';
    textarea.style.top = '0';
    document.body.appendChild(textarea);
    textarea.focus();
    textarea.select();
    const success = document.execCommand('copy');
    document.body.removeChild(textarea);
    return success;
  } catch (err) {
    console.error('Failed to copy to clipboard:', err);
    return false;
  }
}

