import React, { useState, useEffect, useMemo } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  Building2,
  Lock,
  Mail,
  ArrowLeft,
  ShieldCheck,
  KeyRound,
  AlertCircle,
  CheckCircle,
  Loader2,
  ExternalLink,
  Eye,
  EyeOff,
  UserX,
  X,
  Copy,
  Check
} from 'lucide-react';
import {
  signInWithEmailAndPassword,
  setPersistence,
  browserLocalPersistence,
  browserSessionPersistence,
  signOut
} from 'firebase/auth';
import { auth, isFirebaseConfigured, firebaseConfig } from '../lib/firebase';
import {
  getUserProfileFromFirebase,
  getProfilesFromFirebase,
  sendPasswordResetLinkToEmail,
  verifyPasswordResetLinkCode,
  confirmPasswordResetWithCode,
  signInWithGooglePopup,
  isMainAdminEmail
} from '../services/firebaseService';
import { CouncilMember } from '../types';
import { useLanguage } from '../i18n/LanguageContext';
import { Language } from '../i18n/translations';

export function getLocalizedAuthErrorMessage(
  raw: string | null | undefined,
  lang: Language
): string | null {
  if (!raw) return null;
  const str = String(raw).trim();

  if (
    str.includes('auth/wrong-password') ||
    str.includes('auth/invalid-credential') ||
    str.includes('auth/invalid-login-credentials') ||
    str.includes('INVALID_LOGIN_CREDENTIALS') ||
    str.includes('WRONG_PASSWORD') ||
    str.includes('wrong-password')
  ) {
    return lang === 'ar'
      ? 'كلمة المرور غير صحيحة أو بيانات الاعتماد غير صالحة. يرجى المحاولة مرة أخرى أو استخدام رابط "نسيت كلمة المرور؟".'
      : lang === 'en'
      ? 'Incorrect password or invalid credentials. Please try again or use "Forgot Password?".'
      : 'סיסמה שגויה או פרטי התחברות לא תקינים. אנא נסו שנית או השתמשו בקישור ״שכחת סיסמה?״.';
  }

  if (
    str.includes('auth/user-not-found') ||
    str.includes('USER_NOT_FOUND') ||
    str.includes('ACCOUNT_NOT_FOUND')
  ) {
    return lang === 'ar'
      ? 'لم يتم العثور على حساب مسجل لعنوان البريد الإلكتروني هذا.'
      : lang === 'en'
      ? 'No user account found for this email address.'
      : 'לא נמצא חשבון משתמש עבור כתובת דוא"ל זו.';
  }

  if (
    str.includes('auth/operation-not-allowed') ||
    str.includes('OPERATION_NOT_ALLOWED')
  ) {
    return lang === 'ar'
      ? 'تسجيل الدخول بالبريد الإلكتروني وكلمة المرور غير مفعل بعد في Firebase Console. يمكنك تسجيل الدخول عبر Google أو تفعيل Email/Password في Firebase Console.'
      : lang === 'en'
      ? 'Email/Password sign-in is not enabled yet in Firebase Console. You can sign in with Google or enable Email/Password in Firebase Console.'
      : 'התחברות בדוא"ל וסיסמה טרם הופעלה במסוף Firebase. ניתן להתחבר באמצעות Google או להפעיל את ספק Email/Password ב-Firebase Console.';
  }

  if (
    str.includes('auth/too-many-requests') ||
    str.includes('TOO_MANY_ATTEMPTS_TRY_LATER')
  ) {
    return lang === 'ar'
      ? 'عدد كبير جداً من المحاولات غير الناجحة. تم حظر الوصول مؤقتاً. يرجى الانتظار بضع دقائق أو إعادة ضبط كلمة المرور.'
      : lang === 'en'
      ? 'Too many failed attempts. Access temporarily blocked. Please wait a few minutes or reset your password.'
      : 'יותר מדי ניסיונות כושלים. הגישה נחסמה זמנית. אנא המתינו מספר רגעים או השתמשו באיפוס סיסמה.';
  }

  if (
    str.includes('auth/network-request-failed') ||
    str.includes('network-request-failed') ||
    str.includes('Failed to fetch') ||
    str.includes('NetworkError')
  ) {
    return lang === 'ar'
      ? 'خطأ في الاتصال بالشبكة. يرجى التحقق من اتصالك بالإنترنت والمحاولة مجدداً.'
      : lang === 'en'
      ? 'Network error. Please check your internet connection and try again.'
      : 'שגיאת תקשורת עם השרת. אנא בדקו את החיבור לאינטרנט ונסו שוב.';
  }

  if (
    str.includes('auth/invalid-email') ||
    str.includes('INVALID_EMAIL')
  ) {
    return lang === 'ar'
      ? 'عنوان البريد الإلكتروني غير صالح. يرجى التأكد من كتابة البريد بشكل صحيح.'
      : lang === 'en'
      ? 'Invalid email address. Please make sure the format is correct.'
      : 'כתובת אימייל לא חוקית. אנא ודאו שהכתובת הוזנה בפורמט תקין.';
  }

  if (
    str.includes('auth/user-disabled') ||
    str.includes('USER_DISABLED')
  ) {
    return lang === 'ar'
      ? 'تم تعطيل هذا الحساب من قبل مسؤولة النظام.'
      : lang === 'en'
      ? 'This user account has been disabled by the administrator.'
      : 'חשבון משתמש זה הושבת על ידי מנהלת המערכת.';
  }

  if (
    str.includes('auth/email-already-in-use') ||
    str.includes('EMAIL_EXISTS')
  ) {
    return lang === 'ar'
      ? 'عنوان البريد الإلكتروني هذا مستخدم بالفعل. يرجى تسجيل الدخول بكلمة المرور الخاصة بك.'
      : lang === 'en'
      ? 'This email address is already registered. Please sign in with your password.'
      : 'כתובת דוא"ל זו כבר רשומה במערכת. אנא התחברו באמצעות הסיסמה שלכם.';
  }

  if (
    str.includes('auth/weak-password') ||
    str.includes('WEAK_PASSWORD') ||
    str === 'weak-password'
  ) {
    return lang === 'ar'
      ? 'يجب أن تتكون كلمة المرور من 6 أحرف على الأقل.'
      : lang === 'en'
      ? 'Password must be at least 6 characters.'
      : 'הסיסמה חייבת להכיל לפחות 6 תווים.';
  }

  if (
    str.includes('auth/popup-blocked') ||
    str.includes('popup-blocked')
  ) {
    return lang === 'ar'
      ? 'تم حظر النافذة المنبثقة من قبل المتصفح. يرجى السماح بالنوافذ المنبثقة والمحاولة مجدداً.'
      : lang === 'en'
      ? 'The popup window was blocked by your browser. Please allow popups and try again.'
      : 'החלון הקופץ נחסם על ידי הדפדפן. אנא אפשרו חלונות קופצים ונסו שוב.';
  }

  if (
    str.includes('auth/expired-action-code') ||
    str.includes('EXPIRED_OOB_CODE')
  ) {
    return lang === 'ar'
      ? 'انتهت صلاحية رابط إعادة تعيين كلمة المرور. يرجى طلب رابط جديد.'
      : lang === 'en'
      ? 'The password reset link has expired. Please request a new one.'
      : 'קוד איפוס הסיסמה פג תוקף. אנא בקשו קישור איפוס חדש.';
  }

  if (
    str.includes('auth/invalid-action-code') ||
    str.includes('INVALID_OOB_CODE')
  ) {
    return lang === 'ar'
      ? 'رمز إعادة تعيين كلمة المرور غير صالح أو تم استخدامه بالفعل.'
      : lang === 'en'
      ? 'The password reset code is invalid or has already been used.'
      : 'קוד איפוס הסיסמה אינו תקין או שכבר נוצל.';
  }

  if (str.includes('auth/unauthorized-domain')) {
    return lang === 'ar'
      ? 'هذا النطاق غير مصرح به في Firebase Authentication.'
      : lang === 'en'
      ? 'This domain is not authorized in Firebase Authentication.'
      : 'הדומיין אינו מורשה במסוף Firebase Authentication.';
  }

  if (str === 'passwords-dont-match') {
    return lang === 'ar'
      ? 'كلمتا المرور غير متطابقتين.'
      : lang === 'en'
      ? 'Passwords do not match.'
      : 'הסיסמאות אינן תואמות.';
  }

  if (str === 'missing-reset-code') {
    return lang === 'ar'
      ? 'رمز إعادة تعيين كلمة المرور مفقود أو غير صالح.'
      : lang === 'en'
      ? 'Missing or invalid password reset code.'
      : 'קוד איפוס סיסמה חסר או אינו תקין.';
  }

  if (str === 'forgot-send-failed') {
    return lang === 'ar'
      ? 'حدث خطأ أثناء إرسال رابط إعادة تعيين كلمة المرور. يرجى التحقق من صحة بريدك الإلكتروني.'
      : lang === 'en'
      ? 'Error sending password reset link. Please verify your email and try again.'
      : 'שגיאה בשליחת קישור לאיפוס סיסמה. אנא ודאו שכתובת הדוא"ל נכונה.';
  }

  if (str === 'reset-save-failed') {
    return lang === 'ar'
      ? 'حدث خطأ أثناء حفظ كلمة المرور الجديدة. يرجى المحاولة مرة أخرى لاحقاً.'
      : lang === 'en'
      ? 'Error saving new password. Please try again later.'
      : 'שגיאה בעדכון הסיסמה החדשה. אנא נסו שוב מאוחר יותר.';
  }

  if (str === 'google-sign-in-failed') {
    return lang === 'ar'
      ? 'فشل تسجيل الدخول باستخدام Google. يرجى المحاولة مرة أخرى.'
      : lang === 'en'
      ? 'Google sign-in failed. Please try again.'
      : 'ההתחברות באמצעות Google נכשלה. אנא נסו שוב.';
  }

  return lang === 'ar'
    ? 'حدث خطأ أثناء عملية تسجيل الدخول. يرجى المحاولة مرة أخرى.'
    : lang === 'en'
    ? 'An error occurred during sign-in. Please try again.'
    : 'שגיאה בתהליך ההתחברות למערכת. אנא נסו שוב.';
}

interface LoginViewProps {
  onSuccessLogin: (email: string, userProfile?: CouncilMember) => void;
}

type AuthScreenMode = 'login' | 'forgot_request' | 'reset_new_password';

export const LoginView: React.FC<LoginViewProps> = ({ onSuccessLogin }) => {
  const { t, language } = useLanguage();
  const [screenMode, setScreenMode] = useState<AuthScreenMode>('login');

  // Login form state
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [rememberMe, setRememberMe] = useState(true);
  const [loading, setLoading] = useState(false);
  const [googleLoading, setGoogleLoading] = useState(false);
  const [rawErrorCode, setRawErrorCode] = useState<string | null>(null);
  const [showConsoleLink, setShowConsoleLink] = useState(false);
  const [showAccountNotFoundModal, setShowAccountNotFoundModal] = useState(false);
  const [copiedEmail, setCopiedEmail] = useState(false);

  // Forgot password request state
  const [forgotEmailInput, setForgotEmailInput] = useState('');
  const [forgotLoading, setForgotLoading] = useState(false);
  const [rawForgotError, setRawForgotError] = useState<string | null>(null);
  const [forgotSuccess, setForgotSuccess] = useState(false);
  const [forgotNeedsProviderEnable, setForgotNeedsProviderEnable] = useState(false);

  // Reset password confirmation state (when arriving from email link with ?oobCode=...)
  const [oobCode, setOobCode] = useState<string | null>(null);
  const [resetTargetEmail, setResetTargetEmail] = useState<string>('');
  const [newPassword, setNewPassword] = useState('');
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [confirmNewPassword, setConfirmNewPassword] = useState('');
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [resetLoading, setResetLoading] = useState(false);
  const [rawResetError, setRawResetError] = useState<string | null>(null);
  const [resetDone, setResetDone] = useState(false);

  // Dynamically localized error messages - automatically updates when language changes
  const errorMessage = useMemo(
    () => getLocalizedAuthErrorMessage(rawErrorCode, language),
    [rawErrorCode, language]
  );

  const forgotError = useMemo(
    () => getLocalizedAuthErrorMessage(rawForgotError, language),
    [rawForgotError, language]
  );

  const resetError = useMemo(
    () => getLocalizedAuthErrorMessage(rawResetError, language),
    [rawResetError, language]
  );

  // Detect Firebase password reset link parameters (?mode=resetPassword&oobCode=...)
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const mode = params.get('mode');
    const code = params.get('oobCode');
    if ((mode === 'resetPassword' || code) && code) {
      setOobCode(code);
      setScreenMode('reset_new_password');
      setResetLoading(true);
      verifyPasswordResetLinkCode(code)
        .then((res) => {
          if (res.valid && res.email) {
            setResetTargetEmail(res.email);
          } else {
            setRawResetError(res.error || 'auth/invalid-action-code');
          }
        })
        .finally(() => {
          setResetLoading(false);
        });
    }
  }, []);

  const getOwnerMailtoUrl = () => {
    const attemptedEmail = (email || '').trim();
    const subject = language === 'ar'
      ? 'طلب ترتيب صلاحيات الوصول إلى بوابة مجلس الطلاب والشبيبة'
      : (language === 'en'
        ? 'Request Access to Youth & Student Council Portal'
        : 'בקשת הסדרת גישה לפורטל מועצת התלמידים והנוער');
    const body = language === 'ar'
      ? `مرحباً ميكا،\n\nأحاول تسجيل الدخول إلى بوابة مجلس الطلاب والشبيبة باستخدام عنوان البريد الإلكتروني:\n${attemptedEmail || '[البريد الإلكتروني]'}\n\nالحساب غير مسجل حالياً في النظام.\nيرجى التكرم بإضافة حسابي إلى قائمة أعضاء المجلس وترتيب صلاحيات الدخول.\n\nشكراً جزيلاً!`
      : (language === 'en'
        ? `Hi Mika,\n\nI am trying to log in to the Youth & Student Council Portal using the email address:\n${attemptedEmail || '[my email]'}\n\nMy account is not registered in the system yet. Could you please add my account and grant access permissions?\n\nThank you!`
        : `שלום מיקה,\n\nאני מנסה להתחבר לפורטל מועצת התלמידים והנוער באמצעות כתובת הדוא"ל שלי:\n${attemptedEmail || '[כתובת הדוא"ל שלי]'}\n\nהחשבון שלי עדיין אינו רשום במערכת.\nאשמח בבקשה אם תוכלי להוסיף אותי לרשימת חברי המועצה ולהסדיר לי הרשאות כניסה לפורטל.\n\nתודה רבה!`);

    return `mailto:mikamanor@gmail.com?subject=${encodeURIComponent(subject)}&body=${encodeURIComponent(body)}`;
  };

  const handleContactOwner = (e?: React.MouseEvent) => {
    if (e) {
      e.preventDefault();
      e.stopPropagation();
    }
    const mailto = getOwnerMailtoUrl();

    // 1. In iframes (like AI Studio preview), target="_blank" allows handing off to the host OS mail app
    try {
      const link = document.createElement('a');
      link.href = mailto;
      link.target = '_blank';
      link.rel = 'noopener noreferrer';
      document.body.appendChild(link);
      link.click();
      setTimeout(() => {
        try {
          document.body.removeChild(link);
        } catch (_) {}
      }, 350);
    } catch (err) {
      console.warn('Programmatic link click failed:', err);
    }

    // 2. Direct window.location assignment as fallback
    try {
      window.location.href = mailto;
    } catch (err) {
      console.warn('Direct location assign fallback failed:', err);
    }
  };

  const handleCopyOwnerEmail = async (e?: React.MouseEvent) => {
    if (e) {
      e.preventDefault();
      e.stopPropagation();
    }
    const ownerEmail = 'mikamanor@gmail.com';
    try {
      if (navigator?.clipboard?.writeText) {
        await navigator.clipboard.writeText(ownerEmail);
      } else {
        throw new Error('Clipboard API unavailable');
      }
    } catch {
      const el = document.createElement('textarea');
      el.value = ownerEmail;
      el.style.position = 'fixed';
      el.style.opacity = '0';
      document.body.appendChild(el);
      el.select();
      document.execCommand('copy');
      document.body.removeChild(el);
    }
    setCopiedEmail(true);
    setTimeout(() => setCopiedEmail(false), 2500);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setRawErrorCode(null);
    setShowConsoleLink(false);
    setLoading(true);

    const cleanEmail = email.trim().toLowerCase();
    const isMainAdmin = isMainAdminEmail(cleanEmail);

    // Verify if this user exists in the council member roster.
    // Accounts can ONLY be created by administrators through the admin interface!
    const knownMembers = await getProfilesFromFirebase();
    const matchedMember = knownMembers.find(
      (m) => m.email && m.email.trim().toLowerCase() === cleanEmail
    );
    const isKnownUser = Boolean(isMainAdmin || matchedMember);

    if (!isKnownUser) {
      setShowAccountNotFoundModal(true);
      setLoading(false);
      return;
    }

    if (isFirebaseConfigured) {
      try {
        try {
          await setPersistence(
            auth,
            rememberMe ? browserLocalPersistence : browserSessionPersistence
          );
        } catch (persistErr) {
          console.warn('Notice setting persistence in iframe:', persistErr);
        }

        let userCred;
        try {
          userCred = await signInWithEmailAndPassword(auth, cleanEmail, password);
        } catch (signInErr: any) {
          const errCode = signInErr?.code || '';
          console.warn('Firebase signIn notice:', errCode, signInErr?.message);

          // Never auto-create accounts for login attempts!
          if (
            errCode === 'auth/wrong-password' ||
            errCode === 'auth/invalid-credential' ||
            errCode === 'auth/invalid-login-credentials' ||
            errCode === 'auth/user-not-found'
          ) {
            setRawErrorCode('auth/wrong-password');
            setLoading(false);
            return;
          } else if (errCode === 'auth/too-many-requests') {
            setRawErrorCode('auth/too-many-requests');
            setLoading(false);
            return;
          } else if (errCode === 'auth/operation-not-allowed') {
            setShowConsoleLink(true);
            setRawErrorCode('auth/operation-not-allowed');
            setLoading(false);
            return;
          } else {
            throw signInErr;
          }
        }

        if (userCred?.user) {
          const userEmail = (userCred.user.email || cleanEmail).trim().toLowerCase();
          let profile: CouncilMember | null = null;
          try {
            profile = await getUserProfileFromFirebase(userCred.user.uid, userEmail);
          } catch (pErr) {
            console.warn('Profile lookup warning:', pErr);
          }

          if (!profile && matchedMember) {
            profile = {
              ...matchedMember,
              email: userEmail
            };
          }

          if (!profile) {
            // User authenticated in Firebase Auth but has no admin-created profile in the database
            console.warn('Authenticated user without admin-created profile:', userEmail);
            await signOut(auth);
            setShowAccountNotFoundModal(true);
            setLoading(false);
            return;
          }

          onSuccessLogin(userEmail, profile);
          setLoading(false);
          return;
        }
      } catch (err: any) {
        const code = err?.code || '';
        console.warn('Firebase auth sign-in error:', code, err?.message);
        if (code === 'auth/operation-not-allowed') {
          setShowConsoleLink(true);
          setRawErrorCode('auth/operation-not-allowed');
        } else if (
          code === 'auth/wrong-password' ||
          code === 'auth/invalid-credential' ||
          code === 'auth/invalid-login-credentials' ||
          code === 'auth/user-not-found'
        ) {
          setRawErrorCode('auth/wrong-password');
        } else if (code === 'auth/too-many-requests') {
          setRawErrorCode('auth/too-many-requests');
        } else if (code === 'auth/network-request-failed') {
          setRawErrorCode('auth/network-request-failed');
        } else {
          setRawErrorCode(code || err?.message || 'generic');
        }
        setLoading(false);
        return;
      }
    }

    setLoading(false);
  };

  const handleGoogleLogin = async () => {
    setRawErrorCode(null);
    setShowConsoleLink(false);
    setGoogleLoading(true);
    try {
      const res = await signInWithGooglePopup();
      if (res.accountNotFound) {
        setShowAccountNotFoundModal(true);
      } else if (res.success && res.email) {
        onSuccessLogin(res.email, res.profile);
      } else if (res.error && !res.error.includes('popup-closed-by-user')) {
        if (res.error === 'ACCOUNT_NOT_FOUND') {
          setShowAccountNotFoundModal(true);
        } else {
          setRawErrorCode(res.error);
        }
      }
    } finally {
      setGoogleLoading(false);
    }
  };

  const handleForgotSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setRawForgotError(null);
    setForgotNeedsProviderEnable(false);
    setForgotLoading(true);

    try {
      const cleanForgotEmail = forgotEmailInput.trim().toLowerCase();
      const result = await sendPasswordResetLinkToEmail(cleanForgotEmail);
      if (result.success) {
        setForgotSuccess(true);
      } else {
        setRawForgotError(result.error || 'forgot-send-failed');
        if (result.needsProviderEnable) {
          setForgotNeedsProviderEnable(true);
        }
      }
    } catch (err: any) {
      setRawForgotError(err?.message || 'forgot-send-failed');
    } finally {
      setForgotLoading(false);
    }
  };

  const handleConfirmNewPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setRawResetError(null);

    if (newPassword.length < 6) {
      setRawResetError('weak-password');
      return;
    }

    if (newPassword !== confirmNewPassword) {
      setRawResetError('passwords-dont-match');
      return;
    }

    if (!oobCode) {
      setRawResetError('missing-reset-code');
      return;
    }

    setResetLoading(true);
    try {
      const res = await confirmPasswordResetWithCode(oobCode, newPassword);
      if (res.success) {
        setResetDone(true);
        // Clean URL query params without reloading
        window.history.replaceState({}, document.title, window.location.pathname);
      } else {
        setRawResetError(res.error || 'reset-save-failed');
      }
    } finally {
      setResetLoading(false);
    }
  };

  const firebaseAuthProvidersUrl = `https://console.firebase.google.com/project/${firebaseConfig.projectId}/authentication/providers`;

  return (
    <div className="min-h-[80vh] flex items-center justify-center py-6 sm:py-10 px-3 sm:px-6">
      <div className="w-full max-w-md space-y-6">
        
        {/* Brand header */}
        <motion.div
          initial={{ opacity: 0, y: -10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.25 }}
          className="text-center space-y-3"
        >
          <div className="inline-flex items-center justify-center w-14 h-14 sm:w-16 sm:h-16 rounded-2xl bg-gradient-to-br from-blue-700 via-blue-800 to-indigo-900 text-white shadow-lg ring-4 ring-blue-100">
            <Building2 className="w-7 h-7 sm:w-8 sm:h-8" />
          </div>
          <h1 className="text-xl sm:text-3xl font-extrabold text-slate-900 tracking-tight break-words px-2">
            {t('login.title')}
          </h1>
          <p className="text-xs sm:text-sm text-slate-600 max-w-xs mx-auto break-words px-2">
            {t('login.subtitle')}
          </p>
        </motion.div>

        {/* Login / Forgot Password / Set New Password Animated Card */}
        <div className="bg-white rounded-2xl shadow-xl border border-slate-200/80 p-5 sm:p-8 overflow-hidden">
          <AnimatePresence mode="wait">
            {screenMode === 'login' && (
              <motion.div
                key="login-form-view"
                initial={{ opacity: 0, x: 24, scale: 0.98 }}
                animate={{ opacity: 1, x: 0, scale: 1 }}
                exit={{ opacity: 0, x: -24, scale: 0.98 }}
                transition={{ duration: 0.24, ease: [0.16, 1, 0.3, 1] }}
                className="space-y-5"
              >
                <AnimatePresence>
                  {errorMessage && (
                    <motion.div
                      initial={{ opacity: 0, height: 0 }}
                      animate={{ opacity: 1, height: 'auto' }}
                      exit={{ opacity: 0, height: 0 }}
                      className="p-3 bg-red-50 border border-red-200 rounded-xl text-red-700 text-xs space-y-2 overflow-hidden"
                    >
                      <div className="flex items-start gap-2">
                        <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
                        <span className="break-words leading-relaxed">{errorMessage}</span>
                      </div>
                      {showConsoleLink && (
                        <a
                          href={firebaseAuthProvidersUrl}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="inline-flex items-center gap-1.5 text-[11px] font-bold text-blue-700 hover:text-blue-900 underline"
                        >
                          <ExternalLink className="w-3.5 h-3.5" />
                          <span>
                            {language === 'ar'
                              ? 'فتح إعدادات Firebase Authentication'
                              : language === 'en'
                              ? 'Open Firebase Authentication Settings'
                              : 'פתיחת הגדרות Firebase Authentication'}
                          </span>
                        </a>
                      )}
                    </motion.div>
                  )}
                </AnimatePresence>

                <form onSubmit={handleSubmit} className="space-y-4 sm:space-y-5">
                  {/* Username / Email */}
                  <div className="space-y-1.5">
                    <label className="block text-xs font-bold text-slate-700">
                      {t('login.emailLabel')}
                    </label>
                    <div className="relative">
                      <Mail className="w-5 h-5 text-slate-400 absolute right-3 top-2.5 pointer-events-none" />
                      <input
                        type="email"
                        autoCapitalize="none"
                        autoCorrect="off"
                        spellCheck={false}
                        required
                        pattern="^[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}$"
                        value={email}
                        onChange={(e) => setEmail(e.target.value.toLowerCase())}
                        placeholder="name@example.com"
                        className="w-full pr-10 pl-3 py-2.5 bg-slate-50 border border-slate-300 rounded-xl text-slate-900 text-sm focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent transition-all"
                        dir="ltr"
                      />
                    </div>
                  </div>

                  {/* Password */}
                  <div className="space-y-1.5">
                    <div className="flex items-center justify-between gap-2 flex-wrap">
                      <label className="block text-xs font-bold text-slate-700">
                        {t('login.passwordLabel')}
                      </label>
                      <button
                        type="button"
                        onClick={() => {
                          setRawForgotError(null);
                          setRawErrorCode(null);
                          setForgotSuccess(false);
                          setForgotNeedsProviderEnable(false);
                          setForgotEmailInput(email.toLowerCase());
                          setScreenMode('forgot_request');
                        }}
                        className="text-xs font-semibold text-blue-700 hover:text-blue-900 hover:underline cursor-pointer"
                      >
                        {t('login.forgotPassword')}
                      </button>
                    </div>
                    <div className="relative">
                      <Lock className="w-5 h-5 text-slate-400 absolute right-3 top-2.5 pointer-events-none" />
                      <input
                        type={showPassword ? 'text' : 'password'}
                        required
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        placeholder="••••••••••••"
                        className="w-full pr-10 pl-11 py-2.5 bg-slate-50 border border-slate-300 rounded-xl text-slate-900 text-sm focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent transition-all"
                        dir="ltr"
                        autoComplete="current-password"
                      />
                      <button
                        type="button"
                        onClick={() => setShowPassword(!showPassword)}
                        className="absolute left-3 top-2.5 text-slate-400 hover:text-slate-600 focus:outline-none transition-colors"
                        title={
                          showPassword
                            ? language === 'ar'
                              ? 'إخفاء كلمة المرور'
                              : language === 'en'
                              ? 'Hide password'
                              : 'הסתר סיסמה'
                            : language === 'ar'
                            ? 'إظهار كلمة المرور'
                            : language === 'en'
                            ? 'Show password'
                            : 'הצג סיסמה'
                        }
                        aria-label={showPassword ? 'Hide password' : 'Show password'}
                      >
                        {showPassword ? (
                          <EyeOff className="w-5 h-5 text-slate-600" />
                        ) : (
                          <Eye className="w-5 h-5 text-slate-400 hover:text-slate-600" />
                        )}
                      </button>
                    </div>
                  </div>

                  {/* Remember me checkbox */}
                  <div className="flex items-center gap-2">
                    <input
                      id="remember"
                      type="checkbox"
                      checked={rememberMe}
                      onChange={(e) => setRememberMe(e.target.checked)}
                      className="w-4 h-4 text-blue-700 border-slate-300 rounded focus:ring-blue-500 cursor-pointer shrink-0"
                    />
                    <label htmlFor="remember" className="text-xs text-slate-700 cursor-pointer select-none">
                      {t('login.rememberMe')}
                    </label>
                  </div>

                  {/* Submit button */}
                  <button
                    type="submit"
                    disabled={loading || googleLoading}
                    className="w-full py-3 px-4 bg-gradient-to-r from-blue-700 to-indigo-800 hover:from-blue-800 hover:to-indigo-900 text-white font-bold text-sm rounded-xl shadow-md hover:shadow-lg transition-all flex items-center justify-center gap-2 disabled:opacity-60 cursor-pointer"
                  >
                    {loading ? (
                      <>
                        <Loader2 className="w-4 h-4 animate-spin shrink-0" />
                        <span>{t('login.loggingIn')}</span>
                      </>
                    ) : (
                      <>
                        <span>{t('btn.login')}</span>
                        <ArrowLeft className={`w-4 h-4 shrink-0 ${language === 'en' ? 'rotate-180' : ''}`} />
                      </>
                    )}
                  </button>
                </form>

                {/* Divider & Google Sign-In */}
                <div className="relative py-1">
                  <div className="absolute inset-0 flex items-center">
                    <div className="w-full border-t border-slate-200"></div>
                  </div>
                  <div className="relative flex justify-center text-xs">
                    <span className="bg-white px-3 text-slate-400 font-medium">
                      {language === 'ar' ? 'أو' : language === 'en' ? 'or' : 'או'}
                    </span>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={handleGoogleLogin}
                  disabled={loading || googleLoading}
                  className="w-full py-2.5 px-4 bg-white hover:bg-slate-50 text-slate-700 font-bold text-xs sm:text-sm rounded-xl border border-slate-300 shadow-2xs transition-all flex items-center justify-center gap-2.5 disabled:opacity-60 cursor-pointer"
                >
                  {googleLoading ? (
                    <Loader2 className="w-4 h-4 animate-spin text-blue-700 shrink-0" />
                  ) : (
                    <svg className="w-4 h-4 shrink-0" viewBox="0 0 24 24">
                      <path
                        fill="#4285F4"
                        d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"
                      />
                      <path
                        fill="#34A853"
                        d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"
                      />
                      <path
                        fill="#FBBC05"
                        d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z"
                      />
                      <path
                        fill="#EA4335"
                        d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z"
                      />
                    </svg>
                  )}
                  <span>
                    {language === 'ar'
                      ? 'تسجيل الدخول باستخدام Google'
                      : language === 'en'
                      ? 'Sign in with Google'
                      : 'התחברות מהירה באמצעות Google'}
                  </span>
                </button>
              </motion.div>
            )}

            {screenMode === 'forgot_request' && (
              <motion.div
                key="reset-password-request-view"
                initial={{ opacity: 0, x: -24, scale: 0.98 }}
                animate={{ opacity: 1, x: 0, scale: 1 }}
                exit={{ opacity: 0, x: 24, scale: 0.98 }}
                transition={{ duration: 0.24, ease: [0.16, 1, 0.3, 1] }}
                className="space-y-4"
              >
                <div className="flex items-center justify-between border-b border-slate-100 pb-3 gap-2">
                  <h3 className="font-bold text-base sm:text-lg text-slate-900 flex items-center gap-2 min-w-0">
                    <KeyRound className="w-5 h-5 text-blue-700 shrink-0" />
                    <span className="truncate">{t('login.resetPasswordTitle')}</span>
                  </h3>
                  <button
                    type="button"
                    onClick={() => setScreenMode('login')}
                    className="text-slate-400 hover:text-slate-600 font-bold p-1 rounded-lg cursor-pointer"
                  >
                    ✕
                  </button>
                </div>

                <AnimatePresence mode="wait">
                  {forgotSuccess ? (
                    <motion.div
                      key="reset-success"
                      initial={{ opacity: 0, scale: 0.95 }}
                      animate={{ opacity: 1, scale: 1 }}
                      exit={{ opacity: 0, scale: 0.95 }}
                      transition={{ duration: 0.2 }}
                      className="py-4 text-center space-y-3"
                    >
                      <div className="w-12 h-12 bg-emerald-100 text-emerald-700 rounded-full flex items-center justify-center mx-auto">
                        <CheckCircle className="w-6 h-6" />
                      </div>
                      <h4 className="font-bold text-slate-900">{t('login.resetSentTitle')}</h4>
                      <p className="text-xs text-slate-600 leading-relaxed break-words">
                        {t('login.resetSentDescPrefix')}
                        <strong dir="ltr">{forgotEmailInput}</strong>
                        {t('login.resetSentDescSuffix')}
                      </p>
                      <button
                        type="button"
                        onClick={() => setScreenMode('login')}
                        className="w-full py-2.5 bg-slate-900 hover:bg-slate-800 text-white rounded-xl text-xs font-bold mt-2 transition-colors cursor-pointer"
                      >
                        {t('login.backToLogin')}
                      </button>
                    </motion.div>
                  ) : (
                    <motion.form
                      key="reset-form"
                      initial={{ opacity: 0, y: 8 }}
                      animate={{ opacity: 1, y: 0 }}
                      exit={{ opacity: 0, y: -8 }}
                      transition={{ duration: 0.18 }}
                      onSubmit={handleForgotSubmit}
                      className="space-y-4"
                    >
                      <p className="text-xs text-slate-600 leading-relaxed break-words">
                        {t('login.resetInstructions')}
                      </p>

                      <AnimatePresence>
                        {forgotError && (
                          <motion.div
                            initial={{ opacity: 0, height: 0 }}
                            animate={{ opacity: 1, height: 'auto' }}
                            exit={{ opacity: 0, height: 0 }}
                            className="p-3 bg-red-50 border border-red-200 rounded-xl text-red-700 text-xs space-y-2 overflow-hidden"
                          >
                            <div className="flex items-start gap-2">
                              <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
                              <span className="break-words leading-relaxed">{forgotError}</span>
                            </div>
                            {forgotNeedsProviderEnable && (
                              <a
                                href={firebaseAuthProvidersUrl}
                                target="_blank"
                                rel="noopener noreferrer"
                                className="inline-flex items-center gap-1.5 text-[11px] font-bold text-blue-700 hover:text-blue-900 underline"
                              >
                                <ExternalLink className="w-3.5 h-3.5" />
                                <span>
                                  {language === 'ar'
                                    ? 'تفعيل البريد الإلكتروني/كلمة المرور في Firebase Console'
                                    : language === 'en'
                                    ? 'Enable Email/Password in Firebase Console'
                                    : 'הפעלת Email/Password ב-Firebase Console'}
                                </span>
                              </a>
                            )}
                          </motion.div>
                        )}
                      </AnimatePresence>

                      <div className="space-y-1">
                        <label className="block text-xs font-bold text-slate-700">
                          {t('login.emailOnlyLabel')}
                        </label>
                        <input
                          type="email"
                          autoCapitalize="none"
                          autoCorrect="off"
                          spellCheck={false}
                          required
                          pattern="^[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}$"
                          value={forgotEmailInput}
                          onChange={(e) => setForgotEmailInput(e.target.value.toLowerCase())}
                          placeholder="name@example.com"
                          className="w-full p-2.5 bg-slate-50 border border-slate-300 rounded-xl text-sm focus:outline-none focus:ring-2 focus:ring-blue-600"
                          dir="ltr"
                        />
                      </div>
                      <div className="flex flex-wrap items-center justify-end gap-2 pt-2">
                        <button
                          type="button"
                          onClick={() => setScreenMode('login')}
                          className="px-4 py-2 border border-slate-300 rounded-xl text-xs font-bold text-slate-700 hover:bg-slate-50 transition-colors cursor-pointer"
                        >
                          {t('btn.cancel')}
                        </button>
                        <button
                          type="submit"
                          disabled={forgotLoading}
                          className="px-4 py-2 bg-blue-700 hover:bg-blue-800 text-white rounded-xl text-xs font-bold transition-colors flex items-center gap-1.5 disabled:opacity-60 cursor-pointer"
                        >
                          {forgotLoading && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                          <span>{t('login.sendResetLink')}</span>
                        </button>
                      </div>
                    </motion.form>
                  )}
                </AnimatePresence>
              </motion.div>
            )}

            {screenMode === 'reset_new_password' && (
              <motion.div
                key="reset-new-password-view"
                initial={{ opacity: 0, x: -24, scale: 0.98 }}
                animate={{ opacity: 1, x: 0, scale: 1 }}
                exit={{ opacity: 0, x: 24, scale: 0.98 }}
                transition={{ duration: 0.24, ease: [0.16, 1, 0.3, 1] }}
                className="space-y-4"
              >
                <div className="flex items-center justify-between border-b border-slate-100 pb-3 gap-2">
                  <h3 className="font-bold text-base sm:text-lg text-slate-900 flex items-center gap-2 min-w-0">
                    <KeyRound className="w-5 h-5 text-blue-700 shrink-0" />
                    <span className="truncate">
                      {language === 'ar'
                        ? 'تعيين كلمة مرور جديدة'
                        : language === 'en'
                        ? 'Set New Password'
                        : 'הגדרת סיסמה חדשה'}
                    </span>
                  </h3>
                  <button
                    type="button"
                    onClick={() => setScreenMode('login')}
                    className="text-slate-400 hover:text-slate-600 font-bold p-1 rounded-lg cursor-pointer"
                  >
                    ✕
                  </button>
                </div>

                {resetDone ? (
                  <motion.div
                    initial={{ opacity: 0, scale: 0.95 }}
                    animate={{ opacity: 1, scale: 1 }}
                    className="py-4 text-center space-y-3"
                  >
                    <div className="w-12 h-12 bg-emerald-100 text-emerald-700 rounded-full flex items-center justify-center mx-auto">
                      <CheckCircle className="w-6 h-6" />
                    </div>
                    <h4 className="font-bold text-slate-900">
                      {language === 'ar'
                        ? 'تم تحديث كلمة المرور بنجاح!'
                        : language === 'en'
                        ? 'Password updated successfully!'
                        : 'הסיסמה עודכנה בהצלחה!'}
                    </h4>
                    <p className="text-xs text-slate-600">
                      {language === 'ar'
                        ? 'يمكنك الآن تسجيل الدخول باستخدام كلمة المرور الجديدة.'
                        : language === 'en'
                        ? 'You can now sign in using your new password.'
                        : 'כעת ניתן להתחבר למערכת באמצעות הסיסמה החדשה שהגדרת.'}
                    </p>
                    <button
                      type="button"
                      onClick={() => {
                        if (resetTargetEmail) setEmail(resetTargetEmail);
                        setScreenMode('login');
                      }}
                      className="w-full py-2.5 bg-blue-700 hover:bg-blue-800 text-white rounded-xl text-xs font-bold mt-2 transition-colors cursor-pointer"
                    >
                      {t('login.backToLogin')}
                    </button>
                  </motion.div>
                ) : (
                  <form onSubmit={handleConfirmNewPassword} className="space-y-4">
                    {resetTargetEmail && (
                      <p className="text-xs text-slate-600 break-words">
                        {language === 'ar'
                          ? 'إعادة تعيين كلمة المرور للحساب: '
                          : language === 'en'
                          ? 'Resetting password for account: '
                          : 'איפוס סיסמה עבור חשבון: '}
                        <strong dir="ltr">{resetTargetEmail}</strong>
                      </p>
                    )}

                    {resetError && (
                      <div className="p-3 bg-red-50 border border-red-200 rounded-xl text-red-700 text-xs flex items-center gap-2">
                        <AlertCircle className="w-4 h-4 shrink-0" />
                        <span className="break-words">{resetError}</span>
                      </div>
                    )}

                    <div className="space-y-1">
                      <label className="block text-xs font-bold text-slate-700">
                        {language === 'ar'
                          ? 'كلمة المرور الجديدة'
                          : language === 'en'
                          ? 'New Password (at least 6 characters)'
                          : 'סיסמה חדשה (לפחות 6 תווים)'}
                      </label>
                      <div className="relative">
                        <input
                          type={showNewPassword ? 'text' : 'password'}
                          required
                          minLength={6}
                          value={newPassword}
                          onChange={(e) => setNewPassword(e.target.value)}
                          placeholder="••••••••••••"
                          className="w-full p-2.5 pl-11 bg-slate-50 border border-slate-300 rounded-xl text-sm focus:outline-none focus:ring-2 focus:ring-blue-600"
                          dir="ltr"
                        />
                        <button
                          type="button"
                          onClick={() => setShowNewPassword(!showNewPassword)}
                          className="absolute left-3 top-2.5 text-slate-400 hover:text-slate-600 focus:outline-none transition-colors"
                          title={
                            showNewPassword
                              ? language === 'ar'
                                ? 'إخفاء كلمة المرور'
                                : language === 'en'
                                ? 'Hide password'
                                : 'הסתר סיסמה'
                              : language === 'ar'
                              ? 'إظهار كلمة المرور'
                              : language === 'en'
                              ? 'Show password'
                              : 'הצג סיסמה'
                          }
                        >
                          {showNewPassword ? <EyeOff className="w-5 h-5 text-slate-600" /> : <Eye className="w-5 h-5 text-slate-400 hover:text-slate-600" />}
                        </button>
                      </div>
                    </div>

                    <div className="space-y-1">
                      <label className="block text-xs font-bold text-slate-700">
                        {language === 'ar'
                          ? 'تأكيد كلمة المرور الجديدة'
                          : language === 'en'
                          ? 'Confirm New Password'
                          : 'אימות סיסמה חדשה'}
                      </label>
                      <div className="relative">
                        <input
                          type={showConfirmPassword ? 'text' : 'password'}
                          required
                          minLength={6}
                          value={confirmNewPassword}
                          onChange={(e) => setConfirmNewPassword(e.target.value)}
                          placeholder="••••••••••••"
                          className="w-full p-2.5 pl-11 bg-slate-50 border border-slate-300 rounded-xl text-sm focus:outline-none focus:ring-2 focus:ring-blue-600"
                          dir="ltr"
                        />
                        <button
                          type="button"
                          onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                          className="absolute left-3 top-2.5 text-slate-400 hover:text-slate-600 focus:outline-none transition-colors"
                          title={
                            showConfirmPassword
                              ? language === 'ar'
                                ? 'إخفاء كلمة المرور'
                                : language === 'en'
                                ? 'Hide password'
                                : 'הסתר סיסמה'
                              : language === 'ar'
                              ? 'إظهار كلمة المرور'
                              : language === 'en'
                              ? 'Show password'
                              : 'הצג סיסמה'
                          }
                        >
                          {showConfirmPassword ? <EyeOff className="w-5 h-5 text-slate-600" /> : <Eye className="w-5 h-5 text-slate-400 hover:text-slate-600" />}
                        </button>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center justify-end gap-2 pt-2">
                      <button
                        type="button"
                        onClick={() => setScreenMode('login')}
                        className="px-4 py-2 border border-slate-300 rounded-xl text-xs font-bold text-slate-700 hover:bg-slate-50 transition-colors cursor-pointer"
                      >
                        {t('login.backToLogin')}
                      </button>
                      <button
                        type="submit"
                        disabled={resetLoading}
                        className="px-4 py-2 bg-blue-700 hover:bg-blue-800 text-white rounded-xl text-xs font-bold transition-colors flex items-center gap-1.5 disabled:opacity-60 cursor-pointer"
                      >
                        {resetLoading && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                        <span>
                          {language === 'ar'
                            ? 'حفظ كلمة المرور'
                            : language === 'en'
                            ? 'Save New Password'
                            : 'שמירת סיסמה חדשה'}
                        </span>
                      </button>
                    </div>
                  </form>
                )}
              </motion.div>
            )}
          </AnimatePresence>
        </div>

        {/* Security badge */}
        <div className="flex items-center justify-center gap-2 text-xs text-slate-500 text-center px-2">
          <ShieldCheck className="w-4 h-4 text-emerald-600 shrink-0" />
          <span className="break-words">{t('login.securityNotice')}</span>
        </div>

      </div>

      {/* Account Does Not Exist Popup Modal Dialog */}
      <AnimatePresence>
        {showAccountNotFoundModal && (
          <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs">
            <motion.div
              initial={{ opacity: 0, scale: 0.95, y: 15 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.95, y: 15 }}
              transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
              className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl border border-rose-100 overflow-hidden relative text-center"
              dir={language === 'en' ? 'ltr' : 'rtl'}
            >
              {/* Close Button top corner */}
              <button
                type="button"
                onClick={() => setShowAccountNotFoundModal(false)}
                className="absolute top-4 left-4 p-2 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100 transition-colors"
                aria-label="Close"
              >
                <X className="w-5 h-5" />
              </button>

              {/* Red Alert Icon */}
              <div className="w-14 h-14 mx-auto mb-4 bg-rose-50 border-2 border-rose-200 text-rose-600 rounded-full flex items-center justify-center shadow-inner">
                <UserX className="w-7 h-7" />
              </div>

              {/* Title */}
              <h3 className="text-xl font-bold text-slate-900 mb-2">
                {language === 'ar'
                  ? 'الحساب غير موجود في النظام'
                  : language === 'en'
                  ? 'Account Not Found in System'
                  : 'החשבון אינו קיים במערכת'}
              </h3>

              {/* Description */}
              <p className="text-sm sm:text-base text-slate-600 leading-relaxed mb-6">
                {language === 'ar'
                  ? 'لم يتم العثور على حساب مسجل لعنوان البريد الإلكتروني هذا في بوابة مجلس الطلاب والشبيبة. يرجى التواصل مع مسؤولة النظام (ميكا مانور) لإضافة حسابك وترتيب صلاحيات الدخول.'
                  : language === 'en'
                  ? 'No account linked to this email address was found in the Youth & Student Council Portal. To request access and be added to the council member list, please contact the system administrator (Mika Manor).'
                  : 'לא נמצא חשבון מקושר לכתובת זו בפורטל מועצת התלמידים והנוער. להסדרת כניסה והוספה לרשימת חברי המועצה, אנא פנו למנהלת המערכת (מיקה מנור).'}
              </p>

              {/* Owner Info Box */}
              <div className="bg-slate-50 border border-slate-200 rounded-xl p-3.5 mb-6 text-center text-xs sm:text-sm text-slate-700 space-y-2">
                <div className="font-semibold text-slate-900 flex items-center justify-center gap-1.5">
                  <ShieldCheck className="w-4 h-4 text-blue-600" />
                  <span>
                    {language === 'ar'
                      ? 'مسؤولة النظام:'
                      : language === 'en'
                      ? 'System Administrator:'
                      : 'מנהלת המערכת:'}
                  </span>
                  <span>{language === 'en' ? 'Mika Ariel Manor' : 'מיקה אריאל מנור (Mika Manor)'}</span>
                </div>
                <div className="flex items-center justify-center gap-2 pt-0.5 flex-wrap">
                  <button
                    type="button"
                    onClick={handleContactOwner}
                    className="inline-flex items-center gap-1.5 text-blue-600 hover:text-blue-800 font-semibold hover:underline text-xs sm:text-sm cursor-pointer"
                    title={
                      language === 'ar'
                        ? 'فتح تطبيق البريد'
                        : language === 'en'
                        ? 'Open in email app'
                        : 'פתיחה באפליקציית דוא״ל'
                    }
                  >
                    <Mail className="w-3.5 h-3.5" />
                    <span>mikamanor@gmail.com</span>
                  </button>
                  <span className="text-slate-300">•</span>
                  <button
                    type="button"
                    onClick={handleCopyOwnerEmail}
                    className="inline-flex items-center gap-1 text-[11px] sm:text-xs text-slate-600 hover:text-slate-900 bg-white border border-slate-200 px-2 py-0.5 rounded-md hover:bg-slate-100 transition-colors cursor-pointer"
                    title={
                      language === 'ar'
                        ? 'نسخ البريد الإلكتروني'
                        : language === 'en'
                        ? 'Copy email address'
                        : 'העתקת כתובת אימייל'
                    }
                  >
                    {copiedEmail ? (
                      <>
                        <Check className="w-3 h-3 text-emerald-600" />
                        <span className="text-emerald-700 font-bold">
                          {language === 'ar' ? 'تم النسخ!' : language === 'en' ? 'Copied!' : 'הועתק!'}
                        </span>
                      </>
                    ) : (
                      <>
                        <Copy className="w-3 h-3 text-slate-400" />
                        <span>{language === 'ar' ? 'نسخ' : language === 'en' ? 'Copy' : 'העתקה'}</span>
                      </>
                    )}
                  </button>
                </div>
              </div>

              {/* Action Buttons */}
              <div className="flex flex-col sm:flex-row gap-2.5">
                <button
                  type="button"
                  onClick={handleContactOwner}
                  className="flex-1 inline-flex items-center justify-center gap-2 px-4 py-2.5 bg-blue-600 hover:bg-blue-700 active:bg-blue-800 text-white font-medium rounded-xl transition-all shadow-sm text-sm cursor-pointer"
                >
                  <Mail className="w-4 h-4 shrink-0" />
                  <span>
                    {language === 'ar'
                      ? 'فتح تطبيق البريد لمراسلة ميكا'
                      : language === 'en'
                      ? 'Open Email App to Contact Mika'
                      : 'פתיחת אפליקציית דוא״ל לפנייה למיקה מנור'}
                  </span>
                </button>
                <button
                  type="button"
                  onClick={handleCopyOwnerEmail}
                  className="inline-flex items-center justify-center gap-1.5 px-3 py-2.5 bg-slate-100 hover:bg-slate-200 text-slate-700 font-medium rounded-xl transition-colors text-sm cursor-pointer shrink-0"
                  title={
                    language === 'ar'
                      ? 'نسخ البريد الإلكتروني'
                      : language === 'en'
                      ? 'Copy email address'
                      : 'העתקת כתובת אימייל'
                  }
                >
                  {copiedEmail ? (
                    <>
                      <Check className="w-4 h-4 text-emerald-600" />
                      <span className="text-emerald-700 font-semibold">
                        {language === 'ar' ? 'تم النسخ' : language === 'en' ? 'Copied' : 'הועתק'}
                      </span>
                    </>
                  ) : (
                    <>
                      <Copy className="w-4 h-4 text-slate-500" />
                      <span>{language === 'ar' ? 'نسخ' : language === 'en' ? 'Copy Email' : 'העתקת מייל'}</span>
                    </>
                  )}
                </button>
                <button
                  type="button"
                  onClick={() => setShowAccountNotFoundModal(false)}
                  className="px-4 py-2.5 bg-slate-100 hover:bg-slate-200 text-slate-700 font-medium rounded-xl transition-colors text-sm cursor-pointer shrink-0"
                >
                  {language === 'ar' ? 'إغلاق' : language === 'en' ? 'Close' : 'סגירה'}
                </button>
              </div>
            </motion.div>
          </div>
        )}
      </AnimatePresence>
    </div>
  );
};
