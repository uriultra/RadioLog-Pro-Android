import React, { useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { CouncilMember, Meeting, PlenarySummary, AttendanceRecord, DecisionItem } from '../types';
import { 
  Settings, 
  Users, 
  Calendar, 
  CheckSquare, 
  FileText, 
  Plus, 
  Search, 
  Edit3, 
  Trash2, 
  Send, 
  ShieldCheck, 
  UserPlus, 
  Download,
  CheckCircle,
  FilePlus,
  AlertCircle,
  Loader2,
  PenTool
} from 'lucide-react';
import { createUserInFirebase } from '../services/firebaseService';
import { isRegularCouncilMember, isSecretariatMember } from '../lib/roleUtils';
import { SignatureModal } from './SignatureModal';
import { useLanguage } from '../i18n/LanguageContext';
import { COUNCIL_POSITIONS, formatCouncilPosition } from '../i18n/translations';
import { UserAvatar } from './UserAvatar';

interface AdminViewProps {
  councilMembers: CouncilMember[];
  meetings: Meeting[];
  attendanceRecords: AttendanceRecord[];
  summaries: PlenarySummary[];
  onAddMeeting: (newMeeting: Meeting) => Promise<{ success: boolean; error?: string } | void> | void;
  onAddSummary: (newSummary: PlenarySummary) => void;
  onAddMember?: (newMember: CouncilMember) => void;
  onRefreshMembers?: () => void;
  onUpdateMeeting?: (updatedMeeting: Meeting) => void;
  onDeleteMeeting?: (meetingId: string) => Promise<{ success: boolean; error?: string } | void> | void;
  onUpdateSummary?: (updatedSummary: PlenarySummary) => void;
  onDeleteSummary?: (summaryId: string) => void;
  onUpdateMember?: (updatedMember: CouncilMember) => void;
  onDeleteMember?: (memberId: string) => Promise<{ success: boolean; error?: string } | void> | void;
}

export const AdminView: React.FC<AdminViewProps> = ({
  councilMembers,
  meetings,
  attendanceRecords,
  summaries,
  onAddMeeting,
  onAddSummary,
  onAddMember,
  onRefreshMembers,
  onUpdateMeeting,
  onDeleteMeeting,
  onUpdateSummary,
  onDeleteSummary,
  onUpdateMember,
  onDeleteMember
}) => {
  const { t } = useLanguage();
  const [activeTab, setActiveTab] = useState<'users' | 'meetings' | 'attendance' | 'summaries'>('users');
  const [memberSearch, setMemberSearch] = useState('');

  // Dynamic unresponded members calculation for next/selected meeting
  const targetMeetingForAttendance = meetings && meetings.length > 0 ? meetings[0] : null;

  const unrespondedMembers = React.useMemo(() => {
    if (!targetMeetingForAttendance) return [];
    const respondedMemberIds = new Set(
      attendanceRecords
        .filter((r) => r.meetingId === targetMeetingForAttendance.id && r.status !== 'pending')
        .map((r) => r.memberId)
    );
    return councilMembers.filter((m) => !respondedMemberIds.has(m.id));
  }, [councilMembers, meetings, attendanceRecords, targetMeetingForAttendance]);
  const [meetingModalOpen, setMeetingModalOpen] = useState(false);
  const [summaryModalOpen, setSummaryModalOpen] = useState(false);
  const [toastMessage, setToastMessage] = useState<string | null>(null);

  // New User Form State
  const [userModalOpen, setUserModalOpen] = useState(false);
  const [userFullName, setUserFullName] = useState('');
  const [userEmail, setUserEmail] = useState('');
  const [userPassword, setUserPassword] = useState('');
  const [userRole, setUserRole] = useState<'representative' | 'admin'>('representative');
  const [userCouncilPosition, setUserCouncilPosition] = useState<string>('chairperson');
  const [userCustomPosition, setUserCustomPosition] = useState<string>('');
  const [userLoading, setUserLoading] = useState(false);
  const [userError, setUserError] = useState<string | null>(null);

  // Edit Member Modal State
  const [editingMember, setEditingMember] = useState<CouncilMember | null>(null);
  const [editMemberModalOpen, setEditMemberModalOpen] = useState(false);
  const [editMemberName, setEditMemberName] = useState('');
  const [editMemberEmail, setEditMemberEmail] = useState('');
  const [editMemberRole, setEditMemberRole] = useState<'representative' | 'admin'>('representative');
  const [editMemberCouncilPosition, setEditMemberCouncilPosition] = useState<string>('chairperson');
  const [editMemberCustomPosition, setEditMemberCustomPosition] = useState<string>('');
  const [editMemberFaction, setEditMemberFaction] = useState('');
  const [editMemberPhone, setEditMemberPhone] = useState('');
  const [editMemberLoading, setEditMemberLoading] = useState(false);
  const [editMemberError, setEditMemberError] = useState<string | null>(null);

  // Delete Member Confirmation State
  const [memberToDelete, setMemberToDelete] = useState<{ id: string; name: string } | null>(null);
  const [deleteMemberModalOpen, setDeleteMemberModalOpen] = useState(false);
  const [deleteMemberLoading, setDeleteMemberLoading] = useState(false);
  const [deleteMemberError, setDeleteMemberError] = useState<string | null>(null);

  // Delete Meeting Confirmation State
  const [meetingToDelete, setMeetingToDelete] = useState<{ id: string; title: string } | null>(null);
  const [deleteMeetingModalOpen, setDeleteMeetingModalOpen] = useState(false);
  const [deleteMeetingLoading, setDeleteMeetingLoading] = useState(false);
  const [deleteMeetingError, setDeleteMeetingError] = useState<string | null>(null);

  // Edit Meeting Modal State
  const [editingMeeting, setEditingMeeting] = useState<Meeting | null>(null);
  const [editMeetingModalOpen, setEditMeetingModalOpen] = useState(false);
  const [editMeetingTitle, setEditMeetingTitle] = useState('');
  const [editMeetingCategory, setEditMeetingCategory] = useState<'מליאה' | 'ועדת חינוך' | 'ועדת תכנון ובנייה' | 'ועדת כספים' | 'אירוע עירוני'>('מליאה');
  const [editMeetingDate, setEditMeetingDate] = useState('');
  const [editMeetingTime, setEditMeetingTime] = useState('');
  const [editMeetingLocation, setEditMeetingLocation] = useState('');
  const [editMeetingDesc, setEditMeetingDesc] = useState('');
  const [editMeetingAgenda, setEditMeetingAgenda] = useState('');

  // Edit Summary Modal State
  const [editingSummary, setEditingSummary] = useState<PlenarySummary | null>(null);
  const [editSummaryModalOpen, setEditSummaryModalOpen] = useState(false);
  const [editSumMeetingNum, setEditSumMeetingNum] = useState(1);
  const [editSumTitle, setEditSumTitle] = useState('');
  const [editSumDate, setEditSumDate] = useState('');
  const [editSumTopics, setEditSumTopics] = useState('');
  const [editSumText, setEditSumText] = useState('');
  const [editSumProtocolFile, setEditSumProtocolFile] = useState('');

  // New Meeting Form State
  const [newTitle, setNewTitle] = useState('');
  const [newCategory, setNewCategory] = useState<'מליאה' | 'ועדת חינוך' | 'ועדת תכנון ובנייה' | 'ועדת כספים' | 'אירוע עירוני'>('מליאה');
  const [newDate, setNewDate] = useState('2026-09-15');
  const [newTime, setNewTime] = useState('17:00 - 18:30');
  const [newLocation, setNewLocation] = useState('הטמפלר');
  const [newDesc, setNewDesc] = useState('');
  const [newAgendaStr, setNewAgendaStr] = useState('אישור פרוטוקול\nסקירת גזבר\nשאילתות');
  const [createMeetingLoading, setCreateMeetingLoading] = useState(false);
  const [createMeetingError, setCreateMeetingError] = useState<string | null>(null);

  // New Summary Form State
  const [sumMeetingNum, setSumMeetingNum] = useState(1);
  const [sumTitle, setSumTitle] = useState('');
  const [sumDate, setSumDate] = useState(new Date().toISOString().split('T')[0]);
  const [sumLocation, setSumLocation] = useState('אולם המליאה');
  const [sumTopics, setSumTopics] = useState('');
  const [sumText, setSumText] = useState('');
  const [sumSelectedCouncilMembers, setSumSelectedCouncilMembers] = useState<string[]>([]);
  const [sumSelectedSecretariatMembers, setSumSelectedSecretariatMembers] = useState<string[]>([]);
  const [sumChairpersonMemberId, setSumChairpersonMemberId] = useState<string>('');
  const [sumSecretaryMemberId, setSumSecretaryMemberId] = useState<string>('');
  const [sumChairpersonName, setSumChairpersonName] = useState('');
  const [sumSecretaryName, setSumSecretaryName] = useState('');
  const [sumChairpersonSignature, setSumChairpersonSignature] = useState<string>('');
  const [sumSecretarySignature, setSumSecretarySignature] = useState<string>('');
  const [sumDecisions, setSumDecisions] = useState<DecisionItem[]>([]);
  const [createSummaryLoading, setCreateSummaryLoading] = useState(false);
  const [createSummaryError, setCreateSummaryError] = useState<string | null>(null);

  // Sync default signatories when council members are available
  React.useEffect(() => {
    if (councilMembers.length > 0) {
      if (!sumChairpersonMemberId && !sumChairpersonName) {
        const chair = councilMembers.find(m => m.council_position === 'chairperson') || councilMembers[0];
        if (chair) {
          setSumChairpersonMemberId(chair.id);
          setSumChairpersonName(chair.name);
        }
      }
      if (!sumSecretaryMemberId && !sumSecretaryName) {
        const sec = councilMembers.find(m => m.council_position === 'secretary_general' || m.council_position === 'secretary') || 
                    councilMembers.find(m => m.council_position !== 'chairperson') || 
                    councilMembers[1] || 
                    councilMembers[0];
        if (sec) {
          setSumSecretaryMemberId(sec.id);
          setSumSecretaryName(sec.name);
        }
      }
    }
  }, [councilMembers]);

  const selectedChairpersonMember = councilMembers.find(m => m.id === sumChairpersonMemberId) || 
    (sumChairpersonName ? councilMembers.find(m => m.name === sumChairpersonName) : undefined);

  const selectedSecretaryMember = councilMembers.find(m => m.id === sumSecretaryMemberId) || 
    (sumSecretaryName ? councilMembers.find(m => m.name === sumSecretaryName) : undefined);

  const handleSelectChairpersonMember = (memberId: string) => {
    setSumChairpersonMemberId(memberId);
    const member = councilMembers.find(m => m.id === memberId);
    if (member) {
      setSumChairpersonName(member.name);
    } else if (!memberId) {
      setSumChairpersonName('');
    }
  };

  const handleSelectSecretaryMember = (memberId: string) => {
    setSumSecretaryMemberId(memberId);
    const member = councilMembers.find(m => m.id === memberId);
    if (member) {
      setSumSecretaryName(member.name);
    } else if (!memberId) {
      setSumSecretaryName('');
    }
  };

  // Signature modal state for creation form
  const [sigModalOpen, setSigModalOpen] = useState(false);
  const [sigModalTarget, setSigModalTarget] = useState<'chairperson' | 'secretary'>('chairperson');

  const getCategoryLabel = (cat: string) => {
    switch (cat) {
      case 'מליאה': return t('category.plenary');
      case 'ועדת חינוך': return t('category.education');
      case 'ועדת תכנון ובנייה': return t('category.planning');
      case 'ועדת כספים': return t('category.finance');
      case 'אירוע עירוני': return t('category.municipalEvent');
      default: return cat;
    }
  };

  const handleAddSumDecision = () => {
    setSumDecisions(prev => [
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

  const handleRemoveSumDecision = (index: number) => {
    setSumDecisions(prev => prev.filter((_, i) => i !== index));
  };

  const handleUpdateSumDecisionField = (index: number, field: keyof DecisionItem, value: any) => {
    setSumDecisions(prev => prev.map((d, i) => i === index ? { ...d, [field]: value } : d));
  };

  const triggerToast = (msg: string) => {
    setToastMessage(msg);
    setTimeout(() => setToastMessage(null), 3500);
  };

  // Member Edit / Delete Handlers
  const handleOpenEditMember = (member: CouncilMember) => {
    setEditingMember(member);
    setEditMemberName(member.name || '');
    
    const email = member.email || '';
    setEditMemberEmail(email);
    setEditMemberRole(member.isAdmin ? 'admin' : 'representative');
    setEditMemberCouncilPosition(member.council_position || 'chairperson');
    setEditMemberCustomPosition(member.custom_position || '');
    setEditMemberFaction(member.faction || '');
    setEditMemberPhone(member.phone || '');
    setEditMemberError(null);
    setEditMemberModalOpen(true);
  };

  const handleCloseEditMemberModal = () => {
    setEditMemberModalOpen(false);
    setEditingMember(null);
    setEditMemberCouncilPosition('chairperson');
    setEditMemberCustomPosition('');
    setEditMemberError(null);
    setEditMemberLoading(false);
  };

  const handleEditMemberSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingMember) return;
    setEditMemberError(null);

    if (!editMemberName.trim()) {
      setEditMemberError(t('admin.errEnterFullName'));
      return;
    }

    if (!editMemberEmail.trim()) {
      setEditMemberError(t('admin.errEnterValidEmail'));
      return;
    }

    const isNowAdmin = editMemberRole === 'admin';
    const updated: CouncilMember = {
      ...editingMember,
      name: editMemberName.trim(),
      email: editMemberEmail.trim().toLowerCase(),
      role: isNowAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה',
      council_position: editMemberCouncilPosition,
      custom_position: editMemberCouncilPosition === 'custom' ? editMemberCustomPosition.trim() : undefined,
      isAdmin: isNowAdmin,
      faction: editMemberFaction.trim(),
      phone: editMemberPhone.trim()
    };
    try {
      setEditMemberLoading(true);
      if (onUpdateMember) {
        await onUpdateMember(updated);
      }
      setEditMemberModalOpen(false);
      setEditingMember(null);
      setEditMemberError(null);
      triggerToast(t('admin.toastChangesSaved'));
    } catch (err: any) {
      console.error('Error updating council member:', err);
      setEditMemberError(err?.message || t('admin.errUpdatingMember'));
    } finally {
      setEditMemberLoading(false);
    }
  };

  const handleDeleteMemberClick = (memberId: string, memberName: string) => {
    setMemberToDelete({ id: memberId, name: memberName });
    setDeleteMemberError(null);
    setDeleteMemberModalOpen(true);
  };

  const handleConfirmDeleteMember = async () => {
    if (!memberToDelete) return;
    setDeleteMemberLoading(true);
    setDeleteMemberError(null);

    try {
      if (onDeleteMember) {
        const result = await onDeleteMember(memberToDelete.id);
        if (result && typeof result === 'object' && result.success === false) {
          setDeleteMemberError(result.error || t('admin.errDeletingMember'));
          setDeleteMemberLoading(false);
          return;
        }
      }
      setDeleteMemberModalOpen(false);
      setMemberToDelete(null);
      setDeleteMemberError(null);
      triggerToast(t('admin.toastMemberDeleted'));
    } catch (err: any) {
      console.error('Error deleting member:', err);
      setDeleteMemberError(err?.message || t('admin.errDeletingMember'));
    } finally {
      setDeleteMemberLoading(false);
    }
  };

  const handleCancelDeleteMember = () => {
    setDeleteMemberModalOpen(false);
    setMemberToDelete(null);
    setDeleteMemberError(null);
    setDeleteMemberLoading(false);
  };

  // Meeting Edit / Delete Handlers
  const handleOpenEditMeeting = (m: Meeting) => {
    setEditingMeeting(m);
    setEditMeetingTitle(m.title || '');
    setEditMeetingCategory((m.category as any) || 'מליאה');
    setEditMeetingDate(m.date || '');
    setEditMeetingTime(m.time || '');
    setEditMeetingLocation(m.location || '');
    setEditMeetingDesc(m.description || '');
    setEditMeetingAgenda(Array.isArray(m.agenda) ? m.agenda.join('\n') : (m.agenda || ''));
    setEditMeetingModalOpen(true);
  };

  const handleEditMeetingSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingMeeting) return;
    const updated: Meeting = {
      ...editingMeeting,
      title: editMeetingTitle.trim() || 'ישיבת מועצה',
      category: editMeetingCategory,
      date: editMeetingDate,
      time: editMeetingTime,
      location: editMeetingLocation,
      description: editMeetingDesc,
      agenda: editMeetingAgenda.split('\n').filter(Boolean)
    };
    if (onUpdateMeeting) {
      onUpdateMeeting(updated);
    }
    setEditMeetingModalOpen(false);
    setEditingMeeting(null);
    triggerToast(t('admin.toastMeetingUpdated'));
  };

  const handleDeleteMeetingClick = (meetingId: string, meetingTitle: string) => {
    setMeetingToDelete({ id: meetingId, title: meetingTitle });
    setDeleteMeetingError(null);
    setDeleteMeetingModalOpen(true);
  };

  const handleConfirmDeleteMeeting = async () => {
    if (!meetingToDelete) return;
    setDeleteMeetingLoading(true);
    setDeleteMeetingError(null);

    try {
      if (onDeleteMeeting) {
        const result = await onDeleteMeeting(meetingToDelete.id);
        if (result && typeof result === 'object' && result.success === false) {
          setDeleteMeetingError(result.error || t('admin.errDeletingMeeting'));
          setDeleteMeetingLoading(false);
          return;
        }
      }
      setDeleteMeetingModalOpen(false);
      setMeetingToDelete(null);
      setDeleteMeetingError(null);
      triggerToast(t('admin.toastMeetingDeleted'));
    } catch (err: any) {
      console.error('Error deleting meeting:', err);
      setDeleteMeetingError(err?.message || t('admin.errDeletingMeeting'));
    } finally {
      setDeleteMeetingLoading(false);
    }
  };

  const handleCancelDeleteMeeting = () => {
    setDeleteMeetingModalOpen(false);
    setMeetingToDelete(null);
    setDeleteMeetingError(null);
    setDeleteMeetingLoading(false);
  };

  // Summary Edit / Delete Handlers
  const handleOpenEditSummary = (s: PlenarySummary) => {
    setEditingSummary(s);
    setEditSumMeetingNum(s.meetingNumber || 1);
    setEditSumTitle(s.title || '');
    setEditSumDate(s.date || '');
    setEditSumTopics(Array.isArray(s.keyTopics) ? s.keyTopics.join(', ') : '');
    setEditSumText(s.summaryText || '');
    setEditSumProtocolFile(s.protocolFile || '');
    setEditSummaryModalOpen(true);
  };

  const handleEditSummarySubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingSummary) return;
    const updated: PlenarySummary = {
      ...editingSummary,
      meetingNumber: editSumMeetingNum,
      title: editSumTitle.trim() || 'סיכום ישיבת מליאה',
      date: editSumDate,
      keyTopics: editSumTopics.split(',').map(t => t.trim()).filter(Boolean),
      summaryText: editSumText,
      protocolFile: editSumProtocolFile || editingSummary.protocolFile
    };
    if (onUpdateSummary) {
      onUpdateSummary(updated);
    }
    setEditSummaryModalOpen(false);
    setEditingSummary(null);
    triggerToast(t('admin.toastSummaryUpdated'));
  };

  const handleDeleteSummaryClick = (summaryId: string, _summaryTitle: string) => {
    if (onDeleteSummary) {
      onDeleteSummary(summaryId);
    }
    triggerToast(t('admin.toastSummaryDeleted'));
  };

  const handleCreateUserSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setUserError(null);

    if (!userFullName.trim() || !userEmail.trim() || !userPassword) {
      setUserError(t('admin.errFillRequiredFields'));
      return;
    }

    if (userPassword.length < 6) {
      setUserError(t('admin.errPasswordLength'));
      return;
    }

    setUserLoading(true);

    try {
      const result = await createUserInFirebase(
        userFullName.trim(),
        userEmail.trim().toLowerCase(),
        userPassword,
        userRole,
        userCouncilPosition,
        userCouncilPosition === 'custom' ? userCustomPosition.trim() : undefined
      );

      if (!result.success || !result.member) {
        setUserError(result.error || t('admin.errCreatingUserInSystem'));
        setUserLoading(false);
        return;
      }

      if (onAddMember) {
        onAddMember(result.member);
      }
      if (onRefreshMembers) {
        await onRefreshMembers();
      }

      // Reset form & close modal
      setUserFullName('');
      setUserEmail('');
      setUserPassword('');
      setUserRole('representative');
      setUserCouncilPosition('chairperson');
      setUserCustomPosition('');
      setUserModalOpen(false);

      triggerToast(t('admin.toastMemberCreated'));
    } catch (err: any) {
      setUserError(err.message || t('admin.errCreatingUser'));
    } finally {
      setUserLoading(false);
    }
  };

  const handleCreateMeetingSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreateMeetingError(null);
    setCreateMeetingLoading(true);

    try {
      const created: Meeting = {
        id: `meet-${Date.now()}`,
        title: newTitle.trim() || 'ישיבת מועצה חדשה',
        category: newCategory,
        date: newDate,
        time: newTime,
        location: newLocation,
        description: newDesc.trim() || 'ישיבת מועצה מן המניין',
        agenda: newAgendaStr.split('\n').filter(Boolean),
        requiredResponseBy: '2026-09-10'
      };

      if (onAddMeeting) {
        const result = await onAddMeeting(created);
        if (result && typeof result === 'object' && result.success === false) {
          setCreateMeetingError(result.error || t('admin.errCreatingMeeting'));
          setCreateMeetingLoading(false);
          return;
        }
      }

      setMeetingModalOpen(false);
      setCreateMeetingError(null);
      setNewTitle('');
      setNewDesc('');
      setNewTime('17:00 - 18:30');
      setNewLocation('הטמפלר');
      triggerToast(t('admin.toastMeetingCreated'));
    } catch (err: any) {
      console.error('Error creating meeting:', err);
      setCreateMeetingError(err?.message || t('admin.errCreatingMeeting'));
    } finally {
      setCreateMeetingLoading(false);
    }
  };

  const handleCreateSummarySubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreateSummaryLoading(true);
    setCreateSummaryError(null);
    try {
      const keyTopicsList = sumTopics.split(',').map(t => t.trim()).filter(Boolean);

      const created: PlenarySummary = {
        id: crypto.randomUUID(),
        meetingNumber: sumMeetingNum,
        title: sumTitle.trim() || `סיכום מליאה מס' ${sumMeetingNum}`,
        date: sumDate,
        time: '',
        location: sumLocation.trim(),
        keyTopics: keyTopicsList,
        summaryText: sumText.trim(),
        councilAttendees: sumSelectedCouncilMembers,
        secretariatAttendees: sumSelectedSecretariatMembers,
        chairpersonName: sumChairpersonName.trim(),
        secretaryName: sumSecretaryName.trim(),
        chairpersonSignature: sumChairpersonSignature || undefined,
        secretarySignature: sumSecretarySignature || undefined,
        decisions: sumDecisions,
        protocolFile: `protocol_${sumMeetingNum}.pdf`,
        attendeesCount: sumSelectedCouncilMembers.length > 0 ? sumSelectedCouncilMembers.length : undefined
      };

      if (onAddSummary) {
        await onAddSummary(created);
      }

      setSummaryModalOpen(false);
      setSumTitle('');
      setSumTopics('');
      setSumText('');
      setSumSelectedCouncilMembers([]);
      setSumSelectedSecretariatMembers([]);
      setSumChairpersonSignature('');
      setSumSecretarySignature('');
      setSumDecisions([]);

      triggerToast(t('admin.toastSummaryCreated'));
    } catch (err: any) {
      console.error('Error creating summary:', err);
      setCreateSummaryError(err?.message || t('admin.errSavingSummary'));
    } finally {
      setCreateSummaryLoading(false);
    }
  };

  const filteredMembers = councilMembers.filter((m) => {
    if (!m) return false;
    const search = memberSearch.trim().toLowerCase();
    if (!search) return true;
    const name = (m.name || '').toLowerCase();
    const pos = formatCouncilPosition(m.council_position, m.custom_position, t).toLowerCase();
    const role = (m.role || '').toLowerCase();
    const email = (m.email || '').toLowerCase();
    return name.includes(search) || pos.includes(search) || role.includes(search) || email.includes(search);
  });

  return (
    <div className="space-y-6 pb-12">
      
      {/* Admin Header */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-5 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <div className="p-2 bg-purple-50 text-purple-700 rounded-xl">
              <Settings className="w-5 h-5" />
            </div>
            <h1 className="text-xl sm:text-2xl font-extrabold text-slate-900 tracking-tight">
              {t('admin.pageTitle')}
            </h1>
          </div>
          <p className="text-xs text-slate-500 mt-1">
            {t('admin.subtitle')}
          </p>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={() => setMeetingModalOpen(true)}
            className="px-3.5 py-2 bg-blue-700 hover:bg-blue-800 text-white font-bold text-xs rounded-xl shadow-xs transition-colors flex items-center gap-1.5"
          >
            <Plus className="w-4 h-4" />
            <span>{t('admin.newMeeting')}</span>
          </button>

          <button
            onClick={() => setSummaryModalOpen(true)}
            className="px-3.5 py-2 bg-indigo-700 hover:bg-indigo-800 text-white font-bold text-xs rounded-xl shadow-xs transition-colors flex items-center gap-1.5"
          >
            <FilePlus className="w-4 h-4" />
            <span>{t('admin.publishSummary')}</span>
          </button>
        </div>
      </div>

      {/* Admin Section Tabs */}
      <div className="flex items-center gap-2 bg-slate-200/70 p-1.5 rounded-2xl overflow-x-auto scrollbar-none">
        
        {/* Tab 1: Users */}
        <button
          onClick={() => setActiveTab('users')}
          className={`flex-1 min-w-[130px] py-2.5 px-4 rounded-xl font-bold text-xs transition-all flex items-center justify-center gap-2 ${
            activeTab === 'users'
              ? 'bg-white text-slate-900 shadow-md'
              : 'text-slate-700 hover:text-slate-900 hover:bg-slate-100/50'
          }`}
        >
          <Users className="w-4 h-4 text-blue-600" />
          <span>{t('admin.tabUsers')} ({councilMembers.length})</span>
        </button>

        {/* Tab 2: Meetings & Events */}
        <button
          onClick={() => setActiveTab('meetings')}
          className={`flex-1 min-w-[130px] py-2.5 px-4 rounded-xl font-bold text-xs transition-all flex items-center justify-center gap-2 ${
            activeTab === 'meetings'
              ? 'bg-white text-slate-900 shadow-md'
              : 'text-slate-700 hover:text-slate-900 hover:bg-slate-100/50'
          }`}
        >
          <Calendar className="w-4 h-4 text-indigo-600" />
          <span>{t('admin.tabMeetings')} ({meetings.length})</span>
        </button>

        {/* Tab 3: Attendance */}
        <button
          onClick={() => setActiveTab('attendance')}
          className={`flex-1 min-w-[130px] py-2.5 px-4 rounded-xl font-bold text-xs transition-all flex items-center justify-center gap-2 ${
            activeTab === 'attendance'
              ? 'bg-white text-slate-900 shadow-md'
              : 'text-slate-700 hover:text-slate-900 hover:bg-slate-100/50'
          }`}
        >
          <CheckSquare className="w-4 h-4 text-emerald-600" />
          <span>{t('admin.tabAttendance')}</span>
        </button>

        {/* Tab 4: Plenary Summaries */}
        <button
          onClick={() => setActiveTab('summaries')}
          className={`flex-1 min-w-[130px] py-2.5 px-4 rounded-xl font-bold text-xs transition-all flex items-center justify-center gap-2 ${
            activeTab === 'summaries'
              ? 'bg-white text-slate-900 shadow-md'
              : 'text-slate-700 hover:text-slate-900 hover:bg-slate-100/50'
          }`}
        >
          <FileText className="w-4 h-4 text-purple-600" />
          <span>{t('admin.tabSummaries')} ({summaries.length})</span>
        </button>

      </div>

      {/* Toast feedback */}
      <AnimatePresence>
        {toastMessage && (
          <motion.div
            initial={{ opacity: 0, y: -10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -10 }}
            className="p-4 bg-emerald-800 text-white font-bold text-xs rounded-2xl shadow-lg border border-emerald-600 flex items-center justify-between"
          >
            <span>{toastMessage}</span>
            <button onClick={() => setToastMessage(null)} className="text-white hover:opacity-80">✕</button>
          </motion.div>
        )}
      </AnimatePresence>

      {/* SECTION 1: USERS TAB */}
      <AnimatePresence mode="wait">
      {activeTab === 'users' && (
        <motion.div
          key="admin-tab-users"
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -8 }}
          transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
          className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-4 sm:p-5 space-y-4"
        >
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div className="relative max-w-xs w-full">
              <Search className="w-4 h-4 text-slate-400 absolute right-3 top-2.5 pointer-events-none" />
              <input
                type="text"
                value={memberSearch}
                onChange={(e) => setMemberSearch(e.target.value)}
                placeholder={t('admin.searchMemberPlaceholder')}
                className="w-full pr-9 pl-3 py-2 text-xs bg-slate-50 border border-slate-200 rounded-xl focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-600"
              />
            </div>

            <button 
              onClick={() => {
                setUserError(null);
                setUserModalOpen(true);
              }}
              className="flex items-center gap-1.5 px-3.5 py-2 bg-slate-900 text-white font-bold text-xs rounded-xl hover:bg-slate-800 transition-colors shadow-xs"
            >
              <UserPlus className="w-4 h-4" />
              <span>{t('admin.addMember')}</span>
            </button>
          </div>

          <div className="overflow-x-auto border border-slate-200 rounded-xl">
            <table className="w-full text-right text-xs">
              <thead className="bg-slate-50 text-slate-700 font-bold border-b border-slate-200">
                <tr>
                  <th className="p-3">{t('admin.thMember')}</th>
                  <th className="p-3">{t('admin.thCouncilPosition')}</th>
                  <th className="p-3">{t('admin.thContact')}</th>
                  <th className="p-3">{t('admin.thPermissions')}</th>
                  <th className="p-3 text-center">{t('admin.thActions')}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-slate-800">
                {filteredMembers.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="p-8 text-center text-slate-500 font-medium">
                      {t('admin.noUsersFound')}
                    </td>
                  </tr>
                ) : (
                  filteredMembers.map((member) => (
                    <tr key={member.id} className="hover:bg-slate-50/80">
                    <td className="p-3 font-bold flex items-center gap-2.5">
                      <UserAvatar name={member.name} avatarUrl={member.avatar} size="xs" />
                      <span>{member.name}</span>
                    </td>
                    <td className="p-3 text-slate-700 font-medium">
                      {formatCouncilPosition(member.council_position, member.custom_position, t) || (
                        <span className="text-slate-400 font-normal">—</span>
                      )}
                    </td>
                    <td className="p-3 text-slate-500 font-mono text-[11px]" dir="ltr">
                      {member.email}
                    </td>
                    <td className="p-3">
                      {member.isAdmin ? (
                        <span className="px-2 py-0.5 bg-indigo-100 text-indigo-800 font-bold text-[10px] rounded border border-indigo-200 flex items-center gap-1 w-fit">
                          <ShieldCheck className="w-3 h-3" /> {t('admin.badgeAdmin')}
                        </span>
                      ) : (
                        <span className="px-2 py-0.5 bg-slate-100 text-slate-600 font-medium text-[10px] rounded w-fit block">
                          {t('admin.badgeMember')}
                        </span>
                      )}
                    </td>
                    <td className="p-3 text-center space-x-2 space-x-reverse">
                      <button
                        onClick={() => handleOpenEditMember(member)}
                        className="p-1 text-slate-500 hover:text-blue-700 transition-colors"
                        title={t('admin.tooltipEdit')}
                      >
                        <Edit3 className="w-4 h-4 inline" />
                      </button>
                      <button
                        onClick={() => handleDeleteMemberClick(member.id, member.name)}
                        className="p-1 text-slate-500 hover:text-rose-600 transition-colors"
                        title={t('admin.tooltipDelete')}
                      >
                        <Trash2 className="w-4 h-4 inline" />
                      </button>
                    </td>
                  </tr>
                ))
              )}
              </tbody>
            </table>
          </div>
        </motion.div>
      )}

      {/* SECTION 2: MEETINGS TAB */}
      {activeTab === 'meetings' && (
        <motion.div
          key="admin-tab-meetings"
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -8 }}
          transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
          className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-4 sm:p-5 space-y-4"
        >
          <div className="flex items-center justify-between pb-2 border-b border-slate-100">
            <h3 className="font-bold text-sm text-slate-900">
              {t('admin.meetingsSectionTitle')}
            </h3>
            <button
              onClick={() => setMeetingModalOpen(true)}
              className="px-3 py-1.5 bg-blue-700 hover:bg-blue-800 text-white font-bold text-xs rounded-xl flex items-center gap-1"
            >
              <Plus className="w-4 h-4" />
              <span>{t('admin.newMeeting')}</span>
            </button>
          </div>

          <div className="space-y-3">
            {meetings.map((m) => (
              <div key={m.id} className="p-4 bg-slate-50 rounded-xl border border-slate-200/80 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div className="space-y-1">
                  <div className="flex items-center gap-2">
                    <span className="px-2.5 py-0.5 bg-blue-100 text-blue-900 text-[10px] font-bold rounded">
                      {getCategoryLabel(m.category)}
                    </span>
                    <span className="text-xs font-bold text-slate-900">{m.title}</span>
                  </div>
                  <p className="text-xs text-slate-500">
                    {m.date} | {m.time} | {m.location}
                  </p>
                </div>

                <div className="flex items-center gap-2 shrink-0">
                  <button 
                    onClick={() => triggerToast(`${t('admin.toastReminderSent')} ${m.title}`)}
                    className="px-3 py-1.5 bg-white border border-slate-300 text-slate-700 hover:bg-slate-100 font-bold text-xs rounded-xl flex items-center gap-1"
                  >
                    <Send className="w-3.5 h-3.5 text-blue-600" />
                    <span>{t('admin.sendReminder')}</span>
                  </button>
                  <button 
                    onClick={() => handleOpenEditMeeting(m)} 
                    className="p-1.5 text-slate-500 hover:text-blue-700 transition-colors" 
                    title={t('admin.tooltipEdit')}
                  >
                    <Edit3 className="w-4 h-4" />
                  </button>
                  <button 
                    onClick={() => handleDeleteMeetingClick(m.id, m.title)} 
                    className="p-1.5 text-slate-500 hover:text-rose-600 transition-colors" 
                    title={t('admin.tooltipDelete')}
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        </motion.div>
      )}

      {/* SECTION 3: ATTENDANCE OVERSIGHT TAB */}
      {activeTab === 'attendance' && (
        <motion.div
          key="admin-tab-attendance"
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -8 }}
          transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
          className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-4 sm:p-5 space-y-4"
        >
          <div className="flex items-center justify-between pb-2 border-b border-slate-100">
            <div>
              <h3 className="font-bold text-sm text-slate-900">
                {t('admin.attendanceSectionTitle')}
              </h3>
              <p className="text-xs text-slate-500">{t('admin.attendanceSectionSubtitle')}</p>
            </div>

            <button 
              onClick={() => {
                if (unrespondedMembers.length > 0) {
                  triggerToast(t('admin.toastBulkReminderSent').replace('{count}', String(unrespondedMembers.length)));
                } else {
                  triggerToast(t('admin.toastAllResponded'));
                }
              }}
              className="px-3.5 py-2 bg-amber-600 hover:bg-amber-700 text-white font-bold text-xs rounded-xl flex items-center gap-1.5 shadow-xs"
            >
              <Send className="w-4 h-4" />
              <span>{t('admin.sendBulkReminder')}</span>
            </button>
          </div>

          {unrespondedMembers.length > 0 ? (
            <div className="p-4 bg-amber-50/80 rounded-xl border border-amber-200 text-xs text-amber-900 flex items-start gap-3">
              <AlertCircle className="w-5 h-5 text-amber-700 shrink-0 mt-0.5" />
              <div>
                <span className="font-bold block">
                  {unrespondedMembers.length} {t('admin.unrespondedMembersNotice')}
                  {targetMeetingForAttendance ? ` (${targetMeetingForAttendance.title}${targetMeetingForAttendance.date ? ` ב-${targetMeetingForAttendance.date}` : ''})` : ''}:
                </span>
                <span className="mt-1 block text-slate-700">
                  {unrespondedMembers.map((m) => m.name).join(', ')}
                </span>
              </div>
            </div>
          ) : (
            <div className="p-4 bg-emerald-50/80 rounded-xl border border-emerald-200 text-xs text-emerald-900 flex items-start gap-3">
              <CheckCircle className="w-5 h-5 text-emerald-700 shrink-0 mt-0.5" />
              <div>
                <span className="font-bold block">
                  {t('admin.allRespondedNotice')}
                </span>
              </div>
            </div>
          )}
        </motion.div>
      )}

      {/* SECTION 4: PLENARY SUMMARIES PUBLISHER TAB */}
      {activeTab === 'summaries' && (
        <motion.div
          key="admin-tab-summaries"
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -8 }}
          transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
          className="bg-white rounded-2xl border border-slate-200/80 shadow-xs p-4 sm:p-5 space-y-4"
        >
          <div className="flex items-center justify-between pb-2 border-b border-slate-100">
            <h3 className="font-bold text-sm text-slate-900">
              {t('admin.summariesSectionTitle')}
            </h3>
            <button
              onClick={() => setSummaryModalOpen(true)}
              className="px-3.5 py-1.5 bg-indigo-700 hover:bg-indigo-800 text-white font-bold text-xs rounded-xl flex items-center gap-1"
            >
              <FilePlus className="w-4 h-4" />
              <span>{t('admin.publishNewSummary')}</span>
            </button>
          </div>

          <div className="space-y-3">
            {summaries.map((s) => (
              <div key={s.id} className="p-4 bg-slate-50 rounded-xl border border-slate-200/80 flex items-center justify-between gap-2">
                <div className="min-w-0">
                  <span className="font-bold text-xs text-slate-900 block break-words">{s.title}</span>
                  <span className="text-[11px] text-slate-500 block break-words">{t('admin.publishedPrefix')} {s.date} | {t('admin.filePrefix')} {s.protocolFile}</span>
                </div>
                <div className="flex items-center gap-1 shrink-0">
                  <button 
                    onClick={() => handleOpenEditSummary(s)} 
                    className="p-1.5 text-slate-500 hover:text-blue-700 transition-colors"
                    title={t('admin.tooltipEdit')}
                  >
                    <Edit3 className="w-4 h-4" />
                  </button>
                  <button 
                    onClick={() => handleDeleteSummaryClick(s.id, s.title)} 
                    className="p-1.5 text-slate-500 hover:text-rose-600 transition-colors"
                    title={t('admin.tooltipDelete')}
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        </motion.div>
      )}
      </AnimatePresence>

      {/* MODAL: CREATE MEETING */}
      <AnimatePresence>
      {meetingModalOpen && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs"
          onClick={() => setMeetingModalOpen(false)}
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
                <Calendar className="w-5 h-5 text-blue-700" />
                {t('admin.createMeetingTitle')}
              </h3>
              <button onClick={() => setMeetingModalOpen(false)} className="text-slate-400 hover:text-slate-600 font-bold">✕</button>
            </div>

            {createMeetingError && (
              <div className="p-3 bg-red-50 border border-red-200 text-red-700 rounded-xl text-xs font-medium flex items-center justify-between gap-2">
                <span>{createMeetingError}</span>
                <button
                  type="button"
                  onClick={() => setCreateMeetingError(null)}
                  className="text-red-500 hover:text-red-700 font-bold text-sm"
                >
                  ✕
                </button>
              </div>
            )}

            <form onSubmit={handleCreateMeetingSubmit} className="space-y-3 text-xs">
              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingTitleLabel')}</label>
                <input
                  type="text"
                  required
                  value={newTitle}
                  onChange={(e) => setNewTitle(e.target.value)}
                  placeholder={t('admin.meetingTitlePlaceholder')}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingCategoryLabel')}</label>
                  <select
                    value={newCategory}
                    onChange={(e) => setNewCategory(e.target.value as any)}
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
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingDateLabel')}</label>
                  <input
                    type="date"
                    required
                    value={newDate}
                    onChange={(e) => setNewDate(e.target.value)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingHoursLabel')}</label>
                  <input
                    type="text"
                    value={newTime}
                    onChange={(e) => setNewTime(e.target.value)}
                    placeholder="17:00 - 18:30"
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>

                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingLocationLabel')}</label>
                  <input
                    type="text"
                    value={newLocation}
                    onChange={(e) => setNewLocation(e.target.value)}
                    placeholder={t('admin.meetingLocationPlaceholder')}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingAgendaLabel')}</label>
                <textarea
                  rows={3}
                  value={newAgendaStr}
                  onChange={(e) => setNewAgendaStr(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
              </div>

              <div className="flex items-center justify-end gap-2 pt-2">
                <button
                  type="button"
                  disabled={createMeetingLoading}
                  onClick={() => setMeetingModalOpen(false)}
                  className="px-4 py-2 border border-slate-300 rounded-xl text-xs font-bold disabled:opacity-50"
                >
                  {t('btn.cancel')}
                </button>
                <button
                  type="submit"
                  disabled={createMeetingLoading}
                  className="px-4 py-2 bg-blue-700 hover:bg-blue-800 text-white rounded-xl text-xs font-bold flex items-center gap-2 disabled:opacity-50"
                >
                  {createMeetingLoading ? (
                    <>
                      <Loader2 className="w-3.5 h-3.5 animate-spin" />
                      <span>{t('admin.creatingMeeting')}</span>
                    </>
                  ) : (
                    <span>{t('admin.createMeetingAndSend')}</span>
                  )}
                </button>
              </div>
            </form>
          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>

      {/* MODAL: PUBLISH SUMMARY */}
      <AnimatePresence>
      {summaryModalOpen && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs dir-rtl text-right overflow-y-auto"
          onClick={() => setSummaryModalOpen(false)}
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
                <FilePlus className="w-5 h-5 text-indigo-700" />
                {t('admin.publishSummaryModalTitle')}
              </h3>
              <button onClick={() => setSummaryModalOpen(false)} className="text-slate-400 hover:text-slate-600 font-bold text-lg">✕</button>
            </div>

            {createSummaryError && (
              <div className="p-3 bg-rose-50 border border-rose-200 rounded-xl text-xs font-bold text-rose-700 flex items-center gap-2">
                <AlertCircle className="w-4 h-4 text-rose-600 shrink-0" />
                <span>{createSummaryError}</span>
              </div>
            )}

            <form onSubmit={handleCreateSummarySubmit} className="space-y-6 text-xs">
              
              {/* A. פרטי הישיבה */}
              <div className="space-y-3 bg-slate-50 p-4 rounded-2xl border border-slate-200">
                <h4 className="font-extrabold text-sm text-indigo-950 flex items-center gap-2 border-b border-slate-200 pb-2">
                  <span className="bg-indigo-900 text-white w-5 h-5 rounded-full inline-flex items-center justify-center text-xs">A</span>
                  {t('admin.sectionMeetingDetails')}
                </h4>

                <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                  <div>
                    <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingNumberRequired')}</label>
                    <input
                      type="number"
                      required
                      value={sumMeetingNum}
                      onChange={(e) => setSumMeetingNum(Number(e.target.value))}
                      className="w-full p-2.5 bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600 font-bold"
                    />
                  </div>

                  <div>
                    <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingDateRequired')}</label>
                    <input
                      type="date"
                      required
                      value={sumDate}
                      onChange={(e) => setSumDate(e.target.value)}
                      className="w-full p-2.5 bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600 font-bold"
                    />
                  </div>

                  <div>
                    <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingLocation')}</label>
                    <input
                      type="text"
                      value={sumLocation}
                      onChange={(e) => setSumLocation(e.target.value)}
                      placeholder={t('admin.meetingLocationDefault')}
                      className="w-full p-2.5 bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                    />
                  </div>
                </div>

                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.officialSummaryTitle')}</label>
                  <input
                    type="text"
                    required
                    value={sumTitle}
                    onChange={(e) => setSumTitle(e.target.value)}
                    placeholder={t('admin.summaryTitlePlaceholder')}
                    className="w-full p-2.5 bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600 font-bold"
                  />
                </div>
              </div>

              {/* B. נוכחות */}
              <div className="space-y-4 bg-slate-50 p-4 rounded-2xl border border-slate-200">
                <div className="flex items-center justify-between border-b border-slate-200 pb-2">
                  <h4 className="font-extrabold text-sm text-indigo-950 flex items-center gap-2">
                    <span className="bg-indigo-900 text-white w-5 h-5 rounded-full inline-flex items-center justify-center text-xs">B</span>
                    {t('admin.sectionAttendeesList')}
                  </h4>
                </div>

                {/* 1. Council Representatives Only */}
                <div>
                  <div className="flex items-center justify-between mb-1.5">
                    <label className="block font-bold text-slate-800 text-xs">
                      {t('admin.councilAttendeesLabel')} ({sumSelectedCouncilMembers.length} {t('admin.selectedCount')})
                    </label>
                    <div className="flex items-center gap-2 text-[11px] font-bold">
                      <button
                        type="button"
                        onClick={() => setSumSelectedCouncilMembers(councilMembers.filter(isRegularCouncilMember).map(m => m.name))}
                        className="text-indigo-700 hover:underline"
                      >
                        {t('admin.selectAll')}
                      </button>
                      <span>•</span>
                      <button
                        type="button"
                        onClick={() => setSumSelectedCouncilMembers([])}
                        className="text-slate-500 hover:underline"
                      >
                        {t('admin.clearSelection')}
                      </button>
                    </div>
                  </div>
                  {councilMembers.filter(isRegularCouncilMember).length === 0 ? (
                    <p className="text-slate-500 italic text-xs p-2">{t('admin.noCouncilMembersInSystem')}</p>
                  ) : (
                    <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 max-h-36 overflow-y-auto p-2.5 bg-white rounded-xl border border-slate-300">
                      {councilMembers.filter(isRegularCouncilMember).map((m) => {
                        const isChecked = sumSelectedCouncilMembers.includes(m.name);
                        return (
                          <label key={m.id} className="flex items-center gap-2 text-[11px] font-medium text-slate-800 cursor-pointer hover:bg-slate-50 p-1 rounded">
                            <input
                              type="checkbox"
                              checked={isChecked}
                              onChange={(e) => {
                                if (e.target.checked) {
                                  setSumSelectedCouncilMembers(prev => [...prev, m.name]);
                                } else {
                                  setSumSelectedCouncilMembers(prev => prev.filter(name => name !== m.name));
                                }
                              }}
                              className="rounded border-slate-300 text-indigo-600 focus:ring-indigo-500 w-3.5 h-3.5"
                            />
                            <span className="truncate">{m.name}</span>
                          </label>
                        );
                      })}
                    </div>
                  )}
                </div>

                {/* 2. Secretariat / Admin Users Only */}
                <div>
                  <div className="flex items-center justify-between mb-1.5">
                    <label className="block font-bold text-slate-800 text-xs">
                      {t('admin.secretariatAttendeesLabel')} ({sumSelectedSecretariatMembers.length} {t('admin.selectedCount')})
                    </label>
                    <div className="flex items-center gap-2 text-[11px] font-bold">
                      <button
                        type="button"
                        onClick={() => setSumSelectedSecretariatMembers(councilMembers.filter(isSecretariatMember).map(m => m.name))}
                        className="text-indigo-700 hover:underline"
                      >
                        {t('admin.selectAll')}
                      </button>
                      <span>•</span>
                      <button
                        type="button"
                        onClick={() => setSumSelectedSecretariatMembers([])}
                        className="text-slate-500 hover:underline"
                      >
                        {t('admin.clearSelection')}
                      </button>
                    </div>
                  </div>
                  {councilMembers.filter(isSecretariatMember).length === 0 ? (
                    <p className="text-slate-500 italic text-xs p-2">{t('admin.noSecretariatInSystem')}</p>
                  ) : (
                    <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 max-h-36 overflow-y-auto p-2.5 bg-white rounded-xl border border-slate-300">
                      {councilMembers.filter(isSecretariatMember).map((m) => {
                        const isChecked = sumSelectedSecretariatMembers.includes(m.name);
                        return (
                          <label key={m.id} className="flex items-center gap-2 text-[11px] font-medium text-slate-800 cursor-pointer hover:bg-slate-50 p-1 rounded">
                            <input
                              type="checkbox"
                              checked={isChecked}
                              onChange={(e) => {
                                if (e.target.checked) {
                                  setSumSelectedSecretariatMembers(prev => [...prev, m.name]);
                                } else {
                                  setSumSelectedSecretariatMembers(prev => prev.filter(name => name !== m.name));
                                }
                              }}
                              className="rounded border-slate-300 text-indigo-600 focus:ring-indigo-500 w-3.5 h-3.5"
                            />
                            <span className="truncate">{m.name}</span>
                          </label>
                        );
                      })}
                    </div>
                  )}
                </div>
              </div>

              {/* C. סדר היום */}
              <div className="space-y-3 bg-slate-50 p-4 rounded-2xl border border-slate-200">
                <h4 className="font-extrabold text-sm text-indigo-950 flex items-center gap-2 border-b border-slate-200 pb-2">
                  <span className="bg-indigo-900 text-white w-5 h-5 rounded-full inline-flex items-center justify-center text-xs">C</span>
                  {t('admin.sectionAgendaTopics')}
                </h4>
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.agendaTopicsComma')}</label>
                  <input
                    type="text"
                    value={sumTopics}
                    onChange={(e) => setSumTopics(e.target.value)}
                    placeholder={t('admin.agendaTopicsPlaceholder')}
                    className="w-full p-2.5 bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                  />
                </div>
              </div>

              {/* D. מהלך הדיון */}
              <div className="space-y-3 bg-slate-50 p-4 rounded-2xl border border-slate-200">
                <h4 className="font-extrabold text-sm text-indigo-950 flex items-center gap-2 border-b border-slate-200 pb-2">
                  <span className="bg-indigo-900 text-white w-5 h-5 rounded-full inline-flex items-center justify-center text-xs">D</span>
                  {t('admin.sectionDiscussionSummary')}
                </h4>
                <div>
                  <textarea
                    rows={4}
                    required
                    value={sumText}
                    onChange={(e) => setSumText(e.target.value)}
                    placeholder={t('admin.discussionSummaryPlaceholder')}
                    className="w-full p-2.5 bg-white border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600 leading-relaxed"
                  />
                </div>
              </div>

              {/* E & F. החלטות והצבעות */}
              <div className="space-y-3 bg-slate-50 p-4 rounded-2xl border border-slate-200">
                <div className="flex items-center justify-between border-b border-slate-200 pb-2">
                  <h4 className="font-extrabold text-sm text-indigo-950 flex items-center gap-2">
                    <span className="bg-indigo-900 text-white w-5 h-5 rounded-full inline-flex items-center justify-center text-xs">E & F</span>
                    {t('admin.sectionDecisionsAndVotes')} ({sumDecisions.length})
                  </h4>
                  <button
                    type="button"
                    onClick={handleAddSumDecision}
                    className="px-3 py-1.5 bg-indigo-50 hover:bg-indigo-100 text-indigo-800 rounded-lg font-bold text-xs flex items-center gap-1 border border-indigo-200"
                  >
                    <Plus className="w-3.5 h-3.5" />
                    <span>{t('admin.addDecision')}</span>
                  </button>
                </div>

                {sumDecisions.length === 0 ? (
                  <p className="text-slate-500 italic text-center py-2">{t('admin.noDecisionsYet')}</p>
                ) : (
                  <div className="space-y-3">
                    {sumDecisions.map((dec, index) => (
                      <div key={dec.id || index} className="p-3.5 bg-white border border-slate-300 rounded-xl space-y-3">
                        <div className="flex items-center justify-between">
                          <span className="font-bold text-xs text-indigo-900">{t('admin.decisionNumber')} {index + 1}</span>
                          <button
                            type="button"
                            onClick={() => handleRemoveSumDecision(index)}
                            className="text-rose-600 hover:text-rose-800 font-bold text-xs flex items-center gap-1"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                            <span>{t('admin.removeDecision')}</span>
                          </button>
                        </div>

                        <div>
                          <label className="block font-bold text-slate-700 mb-1">{t('admin.decisionTopicRequired')}</label>
                          <input
                            type="text"
                            required
                            value={dec.topic}
                            onChange={(e) => handleUpdateSumDecisionField(index, 'topic', e.target.value)}
                            placeholder={t('admin.decisionTopicSample')}
                            className="w-full p-2 bg-slate-50 border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-600"
                          />
                        </div>

                        <div>
                          <label className="block font-bold text-slate-700 mb-1">{t('admin.decisionDescription')}</label>
                          <textarea
                            rows={2}
                            value={dec.description || ''}
                            onChange={(e) => handleUpdateSumDecisionField(index, 'description', e.target.value)}
                            placeholder={t('admin.decisionDescriptionSample')}
                            className="w-full p-2 bg-slate-50 border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-600"
                          />
                        </div>

                        {/* Voting Toggle */}
                        <div className="p-3 bg-slate-100/80 rounded-xl border border-slate-200 space-y-2">
                          <label className="flex items-center gap-2 font-bold text-slate-800 cursor-pointer">
                            <input
                              type="checkbox"
                              checked={Boolean(dec.hasVote)}
                              onChange={(e) => handleUpdateSumDecisionField(index, 'hasVote', e.target.checked)}
                              className="rounded border-slate-300 text-indigo-600 focus:ring-indigo-500 w-4 h-4"
                            />
                            <span>{t('admin.voteTookPlace')}</span>
                          </label>

                          {dec.hasVote && (
                            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 pt-2 border-t border-slate-200">
                              <div>
                                <label className="block font-bold text-slate-700 mb-0.5">{t('admin.voteForLabel')}</label>
                                <input
                                  type="number"
                                  min={0}
                                  value={dec.votesFor || 0}
                                  onChange={(e) => handleUpdateSumDecisionField(index, 'votesFor', Number(e.target.value))}
                                  className="w-full p-1.5 bg-white border border-slate-300 rounded-lg font-bold text-center"
                                />
                              </div>

                              <div>
                                <label className="block font-bold text-slate-700 mb-0.5">{t('admin.voteAgainstLabel')}</label>
                                <input
                                  type="number"
                                  min={0}
                                  value={dec.votesAgainst || 0}
                                  onChange={(e) => handleUpdateSumDecisionField(index, 'votesAgainst', Number(e.target.value))}
                                  className="w-full p-1.5 bg-white border border-slate-300 rounded-lg font-bold text-center"
                                />
                              </div>

                              <div>
                                <label className="block font-bold text-slate-700 mb-0.5">{t('admin.voteAbstainLabel')}</label>
                                <input
                                  type="number"
                                  min={0}
                                  value={dec.abstain || 0}
                                  onChange={(e) => handleUpdateSumDecisionField(index, 'abstain', Number(e.target.value))}
                                  className="w-full p-1.5 bg-white border border-slate-300 rounded-lg font-bold text-center"
                                />
                              </div>

                              <div>
                                <label className="block font-bold text-slate-700 mb-0.5">{t('admin.voteResultLabel')}</label>
                                <select
                                  value={dec.passed !== false ? 'true' : 'false'}
                                  onChange={(e) => handleUpdateSumDecisionField(index, 'passed', e.target.value === 'true')}
                                  className="w-full p-1.5 bg-white border border-slate-300 rounded-lg font-bold text-center"
                                >
                                  <option value="true">{t('admin.votePassed')}</option>
                                  <option value="false">{t('admin.voteRejected')}</option>
                                </select>
                              </div>
                            </div>
                          )}
                        </div>

                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* G. אישור וחתימות */}
              <div className="space-y-4 bg-slate-50 p-4 rounded-2xl border border-slate-200">
                <h4 className="font-extrabold text-sm text-indigo-950 flex items-center gap-2 border-b border-slate-200 pb-2">
                  <span className="bg-indigo-900 text-white w-5 h-5 rounded-full inline-flex items-center justify-center text-xs">G</span>
                  {t('admin.sectionSignatures')}
                </h4>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  {/* Chairperson */}
                  <div className="bg-white p-3.5 rounded-xl border border-slate-200 space-y-3">
                    <div>
                      <label className="block font-bold text-slate-700 text-xs mb-1.5">{t('admin.chairpersonSignatoryName')}</label>
                      {councilMembers.length === 0 ? (
                        <div className="p-2 text-center text-xs text-slate-400 bg-slate-50 rounded-lg border border-dashed border-slate-200">
                          {t('admin.noMembersFound')}
                        </div>
                      ) : (
                        <select
                          value={sumChairpersonMemberId}
                          onChange={(e) => handleSelectChairpersonMember(e.target.value)}
                          className="w-full p-2 bg-slate-50 border border-slate-300 rounded-xl text-xs font-bold text-slate-800 focus:outline-none focus:ring-2 focus:ring-indigo-600 focus:bg-white cursor-pointer"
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
                    </div>

                    {/* Selected Member Details Card */}
                    {selectedChairpersonMember ? (
                      <div className="flex items-center justify-between p-2.5 bg-indigo-50/70 rounded-xl border border-indigo-100">
                        <div className="flex items-center gap-2.5 min-w-0">
                          <UserAvatar
                            name={selectedChairpersonMember.name}
                            avatarUrl={selectedChairpersonMember.avatar}
                            size="sm"
                            className="border border-indigo-200"
                          />
                          <div className="min-w-0">
                            <p className="text-xs font-extrabold text-slate-900 truncate">{selectedChairpersonMember.name}</p>
                            <p className="text-[11px] font-bold text-indigo-700 truncate">
                              {formatCouncilPosition(selectedChairpersonMember.council_position, selectedChairpersonMember.custom_position, t) || (
                                <span className="text-slate-400 font-normal">—</span>
                              )}
                            </p>
                          </div>
                        </div>
                      </div>
                    ) : sumChairpersonName ? (
                      <div className="p-2.5 bg-slate-50 rounded-xl border border-slate-200 text-xs font-bold text-slate-700">
                        {sumChairpersonName}
                      </div>
                    ) : null}

                    {sumChairpersonSignature ? (
                      <div className="flex flex-col items-center p-2 bg-slate-50 rounded-lg border border-indigo-100">
                        <img src={sumChairpersonSignature} alt={t('admin.chairpersonSigAlt')} className="h-12 object-contain my-1" />
                        <button
                          type="button"
                          onClick={() => {
                            setSigModalTarget('chairperson');
                            setSigModalOpen(true);
                          }}
                          className="text-[11px] font-bold text-indigo-700 hover:underline flex items-center gap-1 cursor-pointer"
                        >
                          <PenTool className="w-3 h-3" /> {t('admin.updateSignature')}
                        </button>
                      </div>
                    ) : (
                      <button
                        type="button"
                        onClick={() => {
                          setSigModalTarget('chairperson');
                          setSigModalOpen(true);
                        }}
                        className="w-full py-2 px-3 border border-dashed border-indigo-300 hover:bg-indigo-50 text-indigo-800 rounded-lg text-xs font-bold flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
                      >
                        <PenTool className="w-3.5 h-3.5 text-indigo-600" />
                        <span>{t('admin.signDigitallyChairperson')}</span>
                      </button>
                    )}
                  </div>

                  {/* Secretary */}
                  <div className="bg-white p-3.5 rounded-xl border border-slate-200 space-y-3">
                    <div>
                      <label className="block font-bold text-slate-700 text-xs mb-1.5">{t('admin.secretarySignatoryName')}</label>
                      {councilMembers.length === 0 ? (
                        <div className="p-2 text-center text-xs text-slate-400 bg-slate-50 rounded-lg border border-dashed border-slate-200">
                          {t('admin.noMembersFound')}
                        </div>
                      ) : (
                        <select
                          value={sumSecretaryMemberId}
                          onChange={(e) => handleSelectSecretaryMember(e.target.value)}
                          className="w-full p-2 bg-slate-50 border border-slate-300 rounded-xl text-xs font-bold text-slate-800 focus:outline-none focus:ring-2 focus:ring-indigo-600 focus:bg-white cursor-pointer"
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
                    </div>

                    {/* Selected Member Details Card */}
                    {selectedSecretaryMember ? (
                      <div className="flex items-center justify-between p-2.5 bg-indigo-50/70 rounded-xl border border-indigo-100">
                        <div className="flex items-center gap-2.5 min-w-0">
                          <UserAvatar
                            name={selectedSecretaryMember.name}
                            avatarUrl={selectedSecretaryMember.avatar}
                            size="sm"
                            className="border border-indigo-200"
                          />
                          <div className="min-w-0">
                            <p className="text-xs font-extrabold text-slate-900 truncate">{selectedSecretaryMember.name}</p>
                            <p className="text-[11px] font-bold text-indigo-700 truncate">
                              {formatCouncilPosition(selectedSecretaryMember.council_position, selectedSecretaryMember.custom_position, t) || (
                                <span className="text-slate-400 font-normal">—</span>
                              )}
                            </p>
                          </div>
                        </div>
                      </div>
                    ) : sumSecretaryName ? (
                      <div className="p-2.5 bg-slate-50 rounded-xl border border-slate-200 text-xs font-bold text-slate-700">
                        {sumSecretaryName}
                      </div>
                    ) : null}

                    {sumSecretarySignature ? (
                      <div className="flex flex-col items-center p-2 bg-slate-50 rounded-lg border border-indigo-100">
                        <img src={sumSecretarySignature} alt={t('admin.secretarySigAlt')} className="h-12 object-contain my-1" />
                        <button
                          type="button"
                          onClick={() => {
                            setSigModalTarget('secretary');
                            setSigModalOpen(true);
                          }}
                          className="text-[11px] font-bold text-indigo-700 hover:underline flex items-center gap-1 cursor-pointer"
                        >
                          <PenTool className="w-3 h-3" /> {t('admin.updateSignature')}
                        </button>
                      </div>
                    ) : (
                      <button
                        type="button"
                        onClick={() => {
                          setSigModalTarget('secretary');
                          setSigModalOpen(true);
                        }}
                        className="w-full py-2 px-3 border border-dashed border-indigo-300 hover:bg-indigo-50 text-indigo-800 rounded-lg text-xs font-bold flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
                      >
                        <PenTool className="w-3.5 h-3.5 text-indigo-600" />
                        <span>{t('admin.signDigitallySecretary')}</span>
                      </button>
                    )}
                  </div>
                </div>
              </div>

              <div className="flex items-center justify-end gap-2 pt-3 border-t border-slate-200">
                <button
                  type="button"
                  onClick={() => setSummaryModalOpen(false)}
                  disabled={createSummaryLoading}
                  className="px-4 py-2.5 border border-slate-300 hover:bg-slate-100 rounded-xl text-xs font-bold disabled:opacity-50"
                >
                  {t('btn.cancel')}
                </button>
                <button
                  type="submit"
                  disabled={createSummaryLoading}
                  className="px-5 py-2.5 bg-indigo-700 hover:bg-indigo-800 text-white rounded-xl text-xs font-extrabold flex items-center gap-2 disabled:opacity-50 shadow-xs"
                >
                  {createSummaryLoading ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin" />
                      <span>{t('admin.savingSupabase')}</span>
                    </>
                  ) : (
                    <span>{t('admin.publishSummaryToArchive')}</span>
                  )}
                </button>
              </div>

            </form>
          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>

      {/* MODAL: CREATE USER */}
      <AnimatePresence>
      {userModalOpen && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs"
          onClick={() => setUserModalOpen(false)}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.94, y: 14 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.94, y: 14 }}
            transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
            onClick={(e) => e.stopPropagation()}
            className="bg-white rounded-2xl sm:rounded-3xl max-w-md w-full max-h-[90vh] overflow-y-auto p-4 sm:p-6 shadow-2xl border border-slate-200 space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-bold text-lg text-slate-900 flex items-center gap-2">
                <UserPlus className="w-5 h-5 text-blue-700" />
                {t('admin.addUserTitle')}
              </h3>
              <button
                type="button"
                onClick={() => setUserModalOpen(false)}
                className="text-slate-400 hover:text-slate-600 font-bold text-base p-1"
              >
                ✕
              </button>
            </div>

            {userError && (
              <div className="p-3 bg-red-50 border border-red-200 rounded-xl text-red-700 text-xs flex items-center gap-2">
                <AlertCircle className="w-4 h-4 shrink-0" />
                <span>{userError}</span>
              </div>
            )}

            <form onSubmit={handleCreateUserSubmit} className="space-y-3.5 text-xs">
              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.fullNameRequired')}</label>
                <input
                  type="text"
                  required
                  value={userFullName}
                  onChange={(e) => setUserFullName(e.target.value)}
                  placeholder={t('admin.fullNamePlaceholder')}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.emailRequired')}</label>
                <input
                  type="email"
                  autoCapitalize="none"
                  autoCorrect="off"
                  spellCheck={false}
                  required
                  pattern="^[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}$"
                  value={userEmail}
                  onChange={(e) => setUserEmail(e.target.value.toLowerCase())}
                  placeholder="user@example.com"
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white text-left"
                  dir="ltr"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.passwordRequired')}</label>
                <input
                  type="password"
                  required
                  minLength={6}
                  value={userPassword}
                  onChange={(e) => setUserPassword(e.target.value)}
                  placeholder={t('admin.passwordPlaceholder')}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white text-left"
                  dir="ltr"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.councilPositionLabel')}</label>
                <select
                  value={userCouncilPosition}
                  onChange={(e) => setUserCouncilPosition(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white"
                >
                  {COUNCIL_POSITIONS.map((pos) => (
                    <option key={pos.key} value={pos.key}>
                      {t(pos.labelKey)}
                    </option>
                  ))}
                </select>
              </div>

              {userCouncilPosition === 'custom' && (
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.customPositionLabel')}</label>
                  <input
                    type="text"
                    value={userCustomPosition}
                    onChange={(e) => setUserCustomPosition(e.target.value)}
                    placeholder={t('admin.customPositionPlaceholder')}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white"
                  />
                </div>
              )}

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.roleRequired')}</label>
                <select
                  value={userRole}
                  onChange={(e) => setUserRole(e.target.value as 'representative' | 'admin')}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white"
                >
                  <option value="representative">{t('admin.roleRepresentativeOption')}</option>
                  <option value="admin">{t('admin.roleAdminOption')}</option>
                </select>
              </div>

              <div className="flex items-center justify-end gap-2 pt-3 border-t border-slate-100">
                <button
                  type="button"
                  onClick={() => setUserModalOpen(false)}
                  disabled={userLoading}
                  className="px-4 py-2 border border-slate-300 hover:bg-slate-100 rounded-xl text-xs font-bold transition-colors disabled:opacity-50"
                >
                  {t('btn.cancel')}
                </button>
                <button
                  type="submit"
                  disabled={userLoading}
                  className="px-4 py-2 bg-blue-700 hover:bg-blue-800 text-white rounded-xl text-xs font-bold transition-colors flex items-center gap-2 disabled:opacity-50"
                >
                  {userLoading ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin" />
                      <span>{t('admin.creatingUser')}</span>
                    </>
                  ) : (
                    <span>{t('admin.createUserBtn')}</span>
                  )}
                </button>
              </div>
            </form>
          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>

      {/* MODAL: EDIT MEMBER */}
      <AnimatePresence>
      {editMemberModalOpen && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs"
          onClick={handleCloseEditMemberModal}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.94, y: 14 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.94, y: 14 }}
            transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
            onClick={(e) => e.stopPropagation()}
            className="bg-white rounded-2xl sm:rounded-3xl max-w-md w-full max-h-[90vh] overflow-y-auto p-4 sm:p-6 shadow-2xl border border-slate-200 space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-bold text-lg text-slate-900 flex items-center gap-2">
                <Edit3 className="w-5 h-5 text-blue-700" />
                {t('admin.editMemberTitle')}
              </h3>
              <button
                type="button"
                onClick={handleCloseEditMemberModal}
                className="text-slate-400 hover:text-slate-600 font-bold text-base p-1 cursor-pointer"
              >
                ✕
              </button>
            </div>

            {editMemberError && (
              <div className="p-3 bg-red-50 border border-red-200 text-red-700 rounded-xl text-xs font-medium flex items-center justify-between gap-2">
                <span>{editMemberError}</span>
                <button
                  type="button"
                  onClick={() => setEditMemberError(null)}
                  className="text-red-500 hover:text-red-700 font-bold text-sm"
                >
                  ✕
                </button>
              </div>
            )}

            <form noValidate onSubmit={handleEditMemberSubmit} className="space-y-3.5 text-xs">
              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.fullNameRequired')}</label>
                <input
                  type="text"
                  required
                  value={editMemberName}
                  onChange={(e) => setEditMemberName(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.emailRequired')}</label>
                <input
                  type="email"
                  autoCapitalize="none"
                  autoCorrect="off"
                  spellCheck={false}
                  required
                  pattern="^[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}$"
                  value={editMemberEmail}
                  onChange={(e) => setEditMemberEmail(e.target.value.toLowerCase())}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white text-left"
                  dir="ltr"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.phoneLabel')}</label>
                <input
                  type="text"
                  value={editMemberPhone}
                  onChange={(e) => setEditMemberPhone(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white text-left"
                  dir="ltr"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.councilPositionLabel')}</label>
                <select
                  value={editMemberCouncilPosition}
                  onChange={(e) => setEditMemberCouncilPosition(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white"
                >
                  {COUNCIL_POSITIONS.map((pos) => (
                    <option key={pos.key} value={pos.key}>
                      {t(pos.labelKey)}
                    </option>
                  ))}
                </select>
              </div>

              {editMemberCouncilPosition === 'custom' && (
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.customPositionLabel')}</label>
                  <input
                    type="text"
                    value={editMemberCustomPosition}
                    onChange={(e) => setEditMemberCustomPosition(e.target.value)}
                    placeholder={t('admin.customPositionPlaceholder')}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white"
                  />
                </div>
              )}

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.roleRequired')}</label>
                <select
                  value={editMemberRole}
                  onChange={(e) => setEditMemberRole(e.target.value as 'representative' | 'admin')}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600 focus:bg-white"
                >
                  <option value="representative">{t('admin.roleMemberOption')}</option>
                  <option value="admin">{t('admin.roleAdminOption')}</option>
                </select>
              </div>

              <div className="flex items-center justify-end gap-2 pt-3 border-t border-slate-100">
                <button
                  type="button"
                  disabled={editMemberLoading}
                  onClick={handleCloseEditMemberModal}
                  className="px-4 py-2 border border-slate-300 hover:bg-slate-100 rounded-xl text-xs font-bold transition-colors disabled:opacity-50 cursor-pointer"
                >
                  {t('btn.cancel')}
                </button>
                <button
                  type="submit"
                  disabled={editMemberLoading}
                  className="px-4 py-2 bg-blue-700 hover:bg-blue-800 text-white rounded-xl text-xs font-bold transition-colors disabled:opacity-50 flex items-center gap-1.5 cursor-pointer"
                >
                  {editMemberLoading ? (
                    <>
                      <Loader2 className="w-3.5 h-3.5 animate-spin" />
                      <span>{t('admin.saving')}</span>
                    </>
                  ) : (
                    <span>{t('admin.saveMemberChanges')}</span>
                  )}
                </button>
              </div>
            </form>
          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>

      {/* MODAL: DELETE MEMBER CONFIRMATION */}
      <AnimatePresence>
      {deleteMemberModalOpen && memberToDelete && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs"
          onClick={handleCancelDeleteMember}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.94, y: 14 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.94, y: 14 }}
            transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
            onClick={(e) => e.stopPropagation()}
            className="bg-white rounded-2xl sm:rounded-3xl max-w-md w-full p-4 sm:p-6 shadow-2xl border border-slate-200 space-y-4 text-right dir-rtl"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-extrabold text-slate-800 text-base flex items-center gap-2">
                <Trash2 className="w-5 h-5 text-rose-600" /> {t('admin.deleteMemberTitle')}
              </h3>
              <button
                type="button"
                onClick={handleCancelDeleteMember}
                className="text-slate-400 hover:text-slate-600 font-bold text-base p-1 cursor-pointer"
              >
                ✕
              </button>
            </div>

            {deleteMemberError && (
              <div className="p-3 bg-red-50 border border-red-200 text-red-700 rounded-xl text-xs font-medium flex items-center justify-between gap-2">
                <span>{deleteMemberError}</span>
                <button
                  type="button"
                  onClick={() => setDeleteMemberError(null)}
                  className="text-red-500 hover:text-red-700 font-bold text-sm"
                >
                  ✕
                </button>
              </div>
            )}

            <p className="text-slate-700 text-sm leading-relaxed">
              {t('admin.confirmDeleteMemberPrompt')} <span className="font-bold text-slate-900">"{memberToDelete.name}"</span>?
            </p>
            <p className="text-slate-500 text-xs">
              {t('admin.deleteMemberWarning')}
            </p>

            <div className="flex justify-end gap-3 pt-3 border-t border-slate-100">
              <button
                type="button"
                disabled={deleteMemberLoading}
                onClick={handleCancelDeleteMember}
                className="px-4 py-2 border border-slate-300 hover:bg-slate-100 rounded-xl text-xs font-bold transition-colors disabled:opacity-50 cursor-pointer"
              >
                {t('btn.cancel')}
              </button>
              <button
                type="button"
                disabled={deleteMemberLoading}
                onClick={handleConfirmDeleteMember}
                className="px-4 py-2 bg-rose-600 hover:bg-rose-700 text-white rounded-xl text-xs font-bold transition-colors shadow-sm flex items-center gap-2 disabled:opacity-50 cursor-pointer"
              >
                {deleteMemberLoading ? (
                  <>
                    <Loader2 className="w-3.5 h-3.5 animate-spin" />
                    <span>{t('admin.deleting')}</span>
                  </>
                ) : (
                  <span>{t('admin.confirmDeleteBtn')}</span>
                )}
              </button>
            </div>
          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>

      {/* MODAL: DELETE MEETING CONFIRMATION */}
      <AnimatePresence>
      {deleteMeetingModalOpen && meetingToDelete && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs"
          onClick={handleCancelDeleteMeeting}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.94, y: 14 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.94, y: 14 }}
            transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
            onClick={(e) => e.stopPropagation()}
            className="bg-white rounded-2xl sm:rounded-3xl max-w-md w-full p-4 sm:p-6 shadow-2xl border border-slate-200 space-y-4 text-right dir-rtl"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-extrabold text-slate-800 text-base flex items-center gap-2">
                <Trash2 className="w-5 h-5 text-rose-600" /> {t('admin.deleteMeetingTitle')}
              </h3>
              <button
                type="button"
                onClick={handleCancelDeleteMeeting}
                className="text-slate-400 hover:text-slate-600 font-bold text-base p-1 cursor-pointer"
              >
                ✕
              </button>
            </div>

            {deleteMeetingError && (
              <div className="p-3 bg-red-50 border border-red-200 text-red-700 rounded-xl text-xs font-medium flex items-center justify-between gap-2">
                <span>{deleteMeetingError}</span>
                <button
                  type="button"
                  onClick={() => setDeleteMeetingError(null)}
                  className="text-red-500 hover:text-red-700 font-bold text-sm"
                >
                  ✕
                </button>
              </div>
            )}

            <p className="text-slate-700 text-sm leading-relaxed">
              {t('admin.confirmDeleteMeetingPrompt')} <span className="font-bold text-slate-900">"{meetingToDelete.title}"</span>?
            </p>
            <p className="text-slate-500 text-xs">
              {t('admin.deleteMeetingWarning')}
            </p>

            <div className="flex justify-end gap-3 pt-3 border-t border-slate-100">
              <button
                type="button"
                disabled={deleteMeetingLoading}
                onClick={handleCancelDeleteMeeting}
                className="px-4 py-2 border border-slate-300 hover:bg-slate-100 rounded-xl text-xs font-bold transition-colors disabled:opacity-50 cursor-pointer"
              >
                {t('btn.cancel')}
              </button>
              <button
                type="button"
                disabled={deleteMeetingLoading}
                onClick={handleConfirmDeleteMeeting}
                className="px-4 py-2 bg-rose-600 hover:bg-rose-700 text-white rounded-xl text-xs font-bold transition-colors shadow-sm flex items-center gap-2 disabled:opacity-50 cursor-pointer"
              >
                {deleteMeetingLoading ? (
                  <>
                    <Loader2 className="w-3.5 h-3.5 animate-spin" />
                    <span>{t('admin.deleting')}</span>
                  </>
                ) : (
                  <span>{t('admin.confirmDeleteBtn')}</span>
                )}
              </button>
            </div>
          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>

      {/* MODAL: EDIT MEETING */}
      <AnimatePresence>
      {editMeetingModalOpen && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs"
          onClick={() => setEditMeetingModalOpen(false)}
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
                <Calendar className="w-5 h-5 text-blue-700" />
                {t('admin.editMeetingModalTitle')}
              </h3>
              <button onClick={() => setEditMeetingModalOpen(false)} className="text-slate-400 hover:text-slate-600 font-bold">✕</button>
            </div>

            <form onSubmit={handleEditMeetingSubmit} className="space-y-3 text-xs">
              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingTitleLabel')}</label>
                <input
                  type="text"
                  required
                  value={editMeetingTitle}
                  onChange={(e) => setEditMeetingTitle(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingCategoryLabel')}</label>
                  <select
                    value={editMeetingCategory}
                    onChange={(e) => setEditMeetingCategory(e.target.value as any)}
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
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingDateLabel')}</label>
                  <input
                    type="date"
                    required
                    value={editMeetingDate}
                    onChange={(e) => setEditMeetingDate(e.target.value)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingHoursLabel')}</label>
                  <input
                    type="text"
                    value={editMeetingTime}
                    onChange={(e) => setEditMeetingTime(e.target.value)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>

                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingLocationLabel')}</label>
                  <input
                    type="text"
                    value={editMeetingLocation}
                    onChange={(e) => setEditMeetingLocation(e.target.value)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.meetingAgendaLabel')}</label>
                <textarea
                  rows={3}
                  value={editMeetingAgenda}
                  onChange={(e) => setEditMeetingAgenda(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-600"
                />
              </div>

              <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
                <button
                  type="button"
                  onClick={() => setEditMeetingModalOpen(false)}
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

      {/* MODAL: EDIT SUMMARY */}
      <AnimatePresence>
      {editSummaryModalOpen && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.2 }}
          className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs"
          onClick={() => setEditSummaryModalOpen(false)}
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
                <FileText className="w-5 h-5 text-indigo-700" />
                {t('admin.editSummaryModalTitle')}
              </h3>
              <button onClick={() => setEditSummaryModalOpen(false)} className="text-slate-400 hover:text-slate-600 font-bold">✕</button>
            </div>

            <form onSubmit={handleEditSummarySubmit} className="space-y-3 text-xs">
              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('summaries.editMeetingNumLabel')}</label>
                  <input
                    type="number"
                    value={editSumMeetingNum}
                    onChange={(e) => setEditSumMeetingNum(Number(e.target.value))}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                  />
                </div>

                <div>
                  <label className="block font-bold text-slate-700 mb-1">{t('summaries.editDateLabel')}</label>
                  <input
                    type="date"
                    value={editSumDate}
                    onChange={(e) => setEditSumDate(e.target.value)}
                    className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                  />
                </div>
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.editSummaryTitleLabel')}</label>
                <input
                  type="text"
                  required
                  value={editSumTitle}
                  onChange={(e) => setEditSumTitle(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('summaries.editTopicsLabel')}</label>
                <input
                  type="text"
                  value={editSumTopics}
                  onChange={(e) => setEditSumTopics(e.target.value)}
                  placeholder={t('summaries.editTopicsPlaceholder')}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 mb-1">{t('admin.editSummaryTextLabel')}</label>
                <textarea
                  rows={4}
                  required
                  value={editSumText}
                  onChange={(e) => setEditSumText(e.target.value)}
                  className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-600"
                />
              </div>

              <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
                <button
                  type="button"
                  onClick={() => setEditSummaryModalOpen(false)}
                  className="px-4 py-2 border border-slate-300 rounded-xl text-xs font-bold"
                >
                  {t('btn.cancel')}
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 bg-indigo-700 hover:bg-indigo-800 text-white rounded-xl text-xs font-bold"
                >
                  {t('btn.saveChanges')}
                </button>
              </div>
            </form>
          </motion.div>
        </motion.div>
      )}
      </AnimatePresence>
      {/* Signature Modal for New Summary Creation */}
      <SignatureModal
        isOpen={sigModalOpen}
        title={sigModalTarget === 'chairperson' ? t('admin.sigModalChairperson') : t('admin.sigModalSecretary')}
        signatoryName={sigModalTarget === 'chairperson' 
          ? (selectedChairpersonMember?.name || sumChairpersonName || t('admin.chairpersonDefaultName')) 
          : (selectedSecretaryMember?.name || sumSecretaryName || t('admin.secretaryDefaultName'))
        }
        existingSignature={sigModalTarget === 'chairperson' ? sumChairpersonSignature : sumSecretarySignature}
        onSave={(dataUrl) => {
          if (sigModalTarget === 'chairperson') {
            setSumChairpersonSignature(dataUrl);
          } else {
            setSumSecretarySignature(dataUrl);
          }
        }}
        onClose={() => setSigModalOpen(false)}
      />
    </div>
  );
};
