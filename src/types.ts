export type PageId = 'dashboard' | 'calendar' | 'attendance' | 'summaries' | 'admin' | 'secretary_agent' | 'settings' | 'login';

export type ThemeMode = 'light' | 'dark' | 'system';

export type RsvpStatus = 'attending' | 'not_attending' | 'unanswered';
export type AttendanceStatus = 'attending' | 'not_attending' | 'unanswered';

export type ActualAttendanceStatus =
  | 'attended' // הגיע/ה בפועל
  | 'canceled_last_minute' // ביטל/ה בדקה ה-90
  | 'attended_last_minute' // עדכן/ה בדקה ה-90 שהוא/היא יכול/ה להגיע
  | 'approved_absence' // לא הגיע/ה באישור מראש
  | 'unexcused_absence'; // לא ענה/תה, לא עדכן/ה ולא הגיע/ה

export type CouncilPositionKey = 
  | 'chairperson'
  | 'deputy_chairperson'
  | 'secretary_general'
  | 'legal_advisor'
  | 'spokesperson'
  | 'nok_chairperson'
  | 'auditor'
  | 'custom'
  | 'secretary'
  | 'treasurer'
  | 'council_member';

export interface CouncilMember {
  id: string;
  name: string;
  role: string; // System authorization role (e.g. 'חבר/ת מועצה', 'מנהל/ת מערכת')
  council_position?: CouncilPositionKey | string; // Council position (display title)
  custom_position?: string; // Custom council position name if council_position === 'custom'
  faction?: string;
  avatar: string;
  email: string;
  phone: string;
  isAdmin?: boolean;
  preferred_language?: 'he' | 'ar' | 'en';
  theme_preference?: ThemeMode;
  read_notifications?: string[];
}

export interface Meeting {
  id: string;
  title: string;
  category: 'מליאה' | 'ועדת חינוך' | 'ועדת תכנון ובנייה' | 'ועדת כספים' | 'אירוע עירוני';
  date: string; // ISO format or formatted YYYY-MM-DD
  time: string; // e.g. '18:00 - 20:30'
  location: string;
  description: string;
  agenda: string[];
  isUrgent?: boolean;
  requiredResponseBy?: string;
  protocolUrl?: string;
}

export interface AttendanceRecord {
  id?: string;
  meetingId: string;
  memberId: string;
  memberName?: string;
  memberRole?: string;
  status: AttendanceStatus; // RSVP status: 'attending' | 'not_attending' | 'unanswered'
  rsvpStatus?: AttendanceStatus;
  actualStatus?: ActualAttendanceStatus; // Separate post-event actual outcome
  updatedAt: string;
  note?: string; // RSVP note
  actualNote?: string; // Administrative post-meeting note
}

export interface DecisionItem {
  id: string;
  topic: string;
  description: string;
  passed?: boolean;
  hasVote?: boolean;
  votesFor?: number;
  votesAgainst?: number;
  abstain?: number;
}

export interface PlenarySummary {
  id: string;
  meetingNumber: number;
  title: string;
  date: string;
  time?: string;
  location?: string;
  keyTopics: string[];
  summaryText: string;
  decisions: DecisionItem[];
  protocolFile: string;
  attendeesCount?: number;
  councilAttendees?: string[];
  secretariatAttendees?: string[];
  chairpersonName?: string;
  secretaryName?: string;
  chairpersonSignature?: string;
  secretarySignature?: string;
}

export interface NotificationItem {
  id: string;
  title: string;
  message: string;
  date: string;
  read: boolean;
  type: 'meeting' | 'attendance' | 'summary' | 'system';
}
