import React, { useState, useRef, useEffect } from 'react';
import {
  Settings as SettingsIcon,
  Cloud,
  User as UserIcon,
  Database,
  Download,
  Upload,
  RefreshCw,
  Trash2,
  CheckCircle2,
  AlertTriangle,
  LogIn,
  LogOut,
  ShieldCheck,
  Sliders,
  Info,
  ChevronDown,
  ChevronUp,
} from 'lucide-react';
import { User } from 'firebase/auth';
import { UserAppData } from '../../types/index.ts';
import { firebaseConfig, clearLocalData, deleteCloudUserData } from '../../lib/firebase.ts';
import {
  exportAppDataJson,
  exportNotesMarkdown,
  exportNotesJson,
  prepareRestore,
  summarizeAppDataCounts,
  formatBackupCountsSummary,
  type PreparedRestoreResult,
} from '../../lib/dataExport.ts';
import { copyText } from '../../lib/clipboard.ts';
import { Button } from '../ui/Button.tsx';
import { RestoreConfirmDialog } from '../common/RestoreConfirmDialog.tsx';
import {
  getTimeFormatPreference,
  setTimeFormatPreference,
  getWeekStartPreference,
  setWeekStartPreference,
  type TimeFormat,
  type WeekStart,
} from '../../lib/dateUtils.ts';
import {
  getTaskRemindersPreference,
  setTaskRemindersPreference,
} from '../../lib/taskUtils.ts';

interface SettingsViewProps {
  currentUser: User | null;
  isCloudSynced: boolean;
  appData: UserAppData;
  onLogin: () => void;
  onLogout: () => void;
  onRestoreData: (data: UserAppData) => void;
  onResetData: () => void;
  onLoadDemoData?: () => void;
  onForceSync?: () => void;
  onOpenAuthDomainModal?: () => void;
  onDeleteCloudAccount?: (uid: string) => Promise<void>;
}

interface SettingsConfirmDialogProps {
  isOpen: boolean;
  title: string;
  description: string;
  confirmLabel: string;
  requireTypedConfirmation?: string;
  errorMessage?: string | null;
  isSubmitting?: boolean;
  onDownloadBackupFirst: () => void;
  onCancel: () => void;
  onConfirm: () => void | Promise<void>;
}

const SettingsConfirmDialog: React.FC<SettingsConfirmDialogProps> = ({
  isOpen,
  title,
  description,
  confirmLabel,
  requireTypedConfirmation,
  errorMessage,
  isSubmitting = false,
  onDownloadBackupFirst,
  onCancel,
  onConfirm,
}) => {
  const cancelButtonRef = useRef<HTMLButtonElement>(null);
  const [downloadedCurrent, setDownloadedCurrent] = useState(false);
  const [typedText, setTypedText] = useState('');

  useEffect(() => {
    if (!isOpen) {
      setDownloadedCurrent(false);
      setTypedText('');
      return;
    }

    cancelButtonRef.current?.focus();

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !isSubmitting) {
        e.preventDefault();
        onCancel();
      }
    };
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, isSubmitting, onCancel]);

  if (!isOpen) return null;

  const isConfirmDisabled =
    isSubmitting ||
    Boolean(requireTypedConfirmation && typedText.trim() !== requireTypedConfirmation);

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/60 backdrop-blur-xs animate-fadeIn"
      onClick={() => {
        if (!isSubmitting) onCancel();
      }}
    >
      <div
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="settings-confirm-title"
        aria-describedby="settings-confirm-desc"
        className="w-full max-w-lg rounded-2xl bg-white border border-slate-200 shadow-2xl p-5 sm:p-6 space-y-4 text-slate-900"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start gap-3">
          <div className="p-2 rounded-xl bg-amber-50 text-amber-600 shrink-0">
            <AlertTriangle className="w-5 h-5" />
          </div>
          <div className="space-y-2 min-w-0 flex-1">
            <h3 id="settings-confirm-title" className="text-base font-bold text-slate-900">
              {title}
            </h3>
            <p id="settings-confirm-desc" className="text-xs sm:text-sm text-slate-600 leading-relaxed">
              {description}
            </p>
            {requireTypedConfirmation && (
              <div className="pt-1 space-y-1.5">
                <label
                  htmlFor="settings-confirm-typed-input"
                  className="block text-xs font-semibold text-slate-700"
                >
                  Type <span className="font-mono font-bold text-rose-700">{requireTypedConfirmation}</span> to confirm
                </label>
                <input
                  id="settings-confirm-typed-input"
                  type="text"
                  value={typedText}
                  onChange={(e) => setTypedText(e.target.value)}
                  disabled={isSubmitting}
                  placeholder={requireTypedConfirmation}
                  autoComplete="off"
                  className="w-full min-h-10 px-3 py-2 text-xs sm:text-sm font-mono border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-rose-600 focus:border-rose-600"
                />
              </div>
            )}
            {errorMessage && (
              <p role="alert" className="text-xs font-semibold text-rose-700 bg-rose-50 border border-rose-200 rounded-lg px-3 py-2">
                {errorMessage}
              </p>
            )}
            {downloadedCurrent && (
              <p className="text-xs font-semibold text-emerald-700">
                Current backup downloaded.
              </p>
            )}
          </div>
        </div>

        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pt-2 border-t border-slate-100">
          <button
            type="button"
            disabled={isSubmitting}
            onClick={() => {
              onDownloadBackupFirst();
              setDownloadedCurrent(true);
            }}
            className="min-h-[44px] inline-flex items-center justify-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-xl transition cursor-pointer disabled:opacity-50"
          >
            <Download className="w-4 h-4 text-slate-600 shrink-0" />
            <span>Download backup first</span>
          </button>

          <div className="flex items-center justify-end gap-2">
            <button
              ref={cancelButtonRef}
              type="button"
              disabled={isSubmitting}
              onClick={onCancel}
              className="min-h-[44px] inline-flex items-center justify-center px-4 py-2 text-xs font-semibold text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition cursor-pointer focus:outline-none focus:ring-2 focus:ring-slate-900 disabled:opacity-50"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={isConfirmDisabled}
              onClick={onConfirm}
              className="min-h-[44px] inline-flex items-center justify-center px-4 py-2 text-xs font-bold text-white bg-rose-600 hover:bg-rose-700 rounded-xl transition cursor-pointer shadow-xs disabled:opacity-50 disabled:cursor-not-allowed"
            >
              {isSubmitting ? 'Deleting...' : confirmLabel}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

const LAST_BACKUP_AT_KEY = 'lifetrack_last_backup_at';

function getNotificationApi():
  | { permission?: NotificationPermission; requestPermission?: () => Promise<NotificationPermission> }
  | undefined {
  if (typeof Notification !== 'undefined') return Notification;
  if (typeof window !== 'undefined' && typeof (window as any).Notification !== 'undefined') {
    return (window as any).Notification;
  }
  return undefined;
}

function getNotificationPermissionInfo(): {
  state: 'granted' | 'denied' | 'default' | 'unsupported';
  label: string;
} {
  if (typeof window === 'undefined') {
    return { state: 'unsupported', label: 'Not supported' };
  }
  const api = getNotificationApi();
  if (!api) {
    return { state: 'unsupported', label: 'Not supported' };
  }
  if (api.permission === 'granted') {
    return { state: 'granted', label: 'Allowed' };
  }
  if (api.permission === 'denied') {
    return { state: 'denied', label: 'Blocked in browser settings' };
  }
  return { state: 'default', label: 'Not asked yet' };
}

function formatDiagnosticsDate(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === '') return 'Never';
  const dt = new Date(value);
  if (Number.isNaN(dt.getTime())) {
    return typeof value === 'string' ? value : 'Never';
  }
  return dt.toLocaleString();
}

export const SettingsView: React.FC<SettingsViewProps> = ({
  currentUser,
  isCloudSynced,
  appData,
  onLogin,
  onLogout,
  onRestoreData,
  onResetData,
  onLoadDemoData,
  onForceSync,
  onOpenAuthDomainModal,
  onDeleteCloudAccount,
}) => {
  const [copiedUid, setCopiedUid] = useState(false);
  const [confirmAction, setConfirmAction] = useState<'sample' | 'reset' | 'deleteAccount' | null>(null);
  const [deleteAccountError, setDeleteAccountError] = useState<string | null>(null);
  const [isDeletingAccount, setIsDeletingAccount] = useState(false);
  const [syncStatus, setSyncStatus] = useState<{ type: 'success' | 'error'; text: string } | null>(null);
  const [pendingRestore, setPendingRestore] = useState<PreparedRestoreResult | null>(null);
  const [timeFormat, setTimeFormatState] = useState<TimeFormat>(() => getTimeFormatPreference());
  const [weekStart, setWeekStartState] = useState<WeekStart>(() => getWeekStartPreference());
  const [taskReminders, setTaskReminders] = useState<boolean>(() => getTaskRemindersPreference());
  const [lastBackupAt, setLastBackupAt] = useState<string | null>(() => {
    try {
      return localStorage.getItem(LAST_BACKUP_AT_KEY);
    } catch {
      return null;
    }
  });
  const [isDiagnosticsOpen, setIsDiagnosticsOpen] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const statusTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const copyUidTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    return () => {
      if (statusTimerRef.current !== null) {
        clearTimeout(statusTimerRef.current);
      }
      if (copyUidTimerRef.current !== null) {
        clearTimeout(copyUidTimerRef.current);
      }
    };
  }, []);

  const isLocalUser = Boolean(
    currentUser &&
      (currentUser.providerData?.[0]?.providerId === 'local' ||
        (typeof currentUser.uid === 'string' && currentUser.uid.startsWith('local_')))
  );

  const showStatus = (text: string, type: 'success' | 'error' = 'success', durationMs = 2500) => {
    if (statusTimerRef.current !== null) {
      clearTimeout(statusTimerRef.current);
      statusTimerRef.current = null;
    }
    setSyncStatus({ type, text });
    statusTimerRef.current = setTimeout(() => {
      setSyncStatus(null);
      statusTimerRef.current = null;
    }, durationMs);
  };

  const handleTimeFormatChange = (fmt: TimeFormat) => {
    setTimeFormatState(fmt);
    setTimeFormatPreference(fmt);
    showStatus(`Time format updated to ${fmt === '12h' ? '12-Hour' : '24-Hour'}`, 'success', 2500);
  };

  const handleWeekStartChange = (ws: WeekStart) => {
    setWeekStartState(ws);
    setWeekStartPreference(ws);
    showStatus(`Calendar week start updated to ${ws === 'mon' ? 'Monday' : 'Sunday'}`, 'success', 2500);
  };

  const handleToggleTaskReminders = async () => {
    if (taskReminders) {
      setTaskReminders(false);
      setTaskRemindersPreference(false);
      showStatus('Task reminders disabled', 'success', 2500);
      return;
    }

    const notificationApi = typeof window !== 'undefined' ? getNotificationApi() : undefined;
    if (!notificationApi) {
      showStatus('Browser notifications are not supported in this environment.', 'error', 3500);
      return;
    }

    let permission = notificationApi.permission ?? 'default';
    if (permission === 'default' && typeof notificationApi.requestPermission === 'function') {
      try {
        permission = await notificationApi.requestPermission();
      } catch {
        permission = 'denied';
      }
    }

    if (permission === 'granted') {
      setTaskReminders(true);
      setTaskRemindersPreference(true);
      showStatus('Task reminders enabled for tasks due in the next 24 hours.', 'success', 3000);
    } else {
      setTaskReminders(false);
      setTaskRemindersPreference(false);
      showStatus('Notification permission denied. Enable notifications in browser settings.', 'error', 4000);
    }
  };

  // Export JSON backup
  const handleExportJson = () => {
    exportAppDataJson(appData);
    const backupIso = new Date().toISOString();
    try {
      localStorage.setItem(LAST_BACKUP_AT_KEY, backupIso);
    } catch {
      // ignore storage failure
    }
    setLastBackupAt(backupIso);
    const counts = summarizeAppDataCounts(appData);
    showStatus(`Backup downloaded (${formatBackupCountsSummary(counts)})`, 'success', 3500);
  };

  // Import JSON backup using shared prepareRestore + confirmation dialog
  const handleImportFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    try {
      const prepared = await prepareRestore(file);
      setPendingRestore(prepared);
      if (statusTimerRef.current !== null) {
        clearTimeout(statusTimerRef.current);
        statusTimerRef.current = null;
      }
      setSyncStatus(null);
    } catch (err: any) {
      setPendingRestore(null);
      showStatus(err?.message || "That file isn't valid JSON", 'error', 4000);
    } finally {
      e.target.value = '';
    }
  };

  const handleCopyUid = async () => {
    if (!currentUser?.uid) return;
    const copied = await copyText(currentUser.uid);
    if (copyUidTimerRef.current !== null) {
      clearTimeout(copyUidTimerRef.current);
      copyUidTimerRef.current = null;
    }
    if (copied) {
      setCopiedUid(true);
      copyUidTimerRef.current = setTimeout(() => {
        setCopiedUid(false);
        copyUidTimerRef.current = null;
      }, 2000);
    } else {
      setCopiedUid(false);
      showStatus("Couldn't copy", 'error', 3000);
    }
  };

  return (
    <div id="settings-view" className="space-y-6 animate-fadeIn pb-12">
      {/* Header */}
      <div className="bg-gradient-to-b from-white to-slate-50/50 p-5 sm:p-6 rounded-2xl border border-slate-200/90 shadow-[0_2px_8px_rgba(0,0,0,0.02)]">
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-slate-900 text-white shadow-xs">
            <SettingsIcon className="w-5 h-5 text-indigo-400" />
          </div>
          <div>
            <h1 className="text-xl sm:text-2xl font-extrabold text-slate-900 tracking-tight">
              Settings & Preferences
            </h1>
            <p className="text-xs text-slate-500 mt-0.5">
              Account sync, Firebase database configuration, backups, and preferences.
            </p>
          </div>
        </div>
      </div>

      {syncStatus && (
        <div
          role="status"
          aria-live="polite"
          className={`p-4 rounded-xl border text-sm flex items-center gap-2 ${
            syncStatus.type === 'error'
              ? 'bg-rose-50 border-rose-200 text-rose-800'
              : 'bg-emerald-50 border-emerald-200 text-emerald-800'
          }`}
        >
          {syncStatus.type === 'error' ? (
            <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0" />
          ) : (
            <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
          )}
          <span>{syncStatus.text}</span>
        </div>
      )}

      {/* 1. Account & Cloud Sync Section */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs space-y-5">
        <div className="flex flex-wrap items-start sm:items-center justify-between gap-3 border-b border-slate-100 pb-4">
          <div className="min-w-0">
            <h2 className="text-base font-bold text-slate-900 flex items-center gap-2">
              <Cloud className="w-5 h-5 text-emerald-600 shrink-0" />
              <span>Firebase Cloud Synchronization</span>
            </h2>
            <p className="text-xs text-slate-500 mt-0.5">
              {isLocalUser
                ? 'Your data is saved in this browser only. Sign in with Google to sync across devices.'
                : 'Sync tasks, habits, transactions, and notes across all your devices in real time.'}
            </p>
          </div>
          <div className="flex items-center gap-2 shrink-0">
            <span
              className={`px-2.5 py-1 rounded-full text-xs font-semibold flex items-center gap-1.5 whitespace-nowrap ${
                isCloudSynced
                  ? 'bg-emerald-100 text-emerald-800'
                  : 'bg-amber-100 text-amber-800'
              }`}
            >
              <span
                className={`w-2 h-2 rounded-full shrink-0 ${
                  isCloudSynced ? 'bg-emerald-500' : 'bg-amber-500'
                }`}
              />
              <span>{isCloudSynced ? 'Connected' : 'Local Storage Only'}</span>
            </span>
          </div>
        </div>

        {currentUser ? (
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 p-4 rounded-xl bg-slate-50 border border-slate-200">
            <div className="flex items-center gap-3">
              {currentUser.photoURL ? (
                <img
                  src={currentUser.photoURL}
                  alt={currentUser.displayName || 'User'}
                  className="w-12 h-12 rounded-full border border-slate-300 object-cover"
                />
              ) : (
                <div className="w-12 h-12 rounded-full bg-slate-200 flex items-center justify-center font-bold text-slate-700">
                  <UserIcon className="w-6 h-6" />
                </div>
              )}
              <div>
                <p className="text-sm font-bold text-slate-900">
                  {currentUser.displayName || 'Signed In User'}
                </p>
                <p className="text-xs text-slate-500">
                  {isLocalUser ? 'This device only' : currentUser.email}
                </p>
                {!isLocalUser && (
                  <div className="flex items-center gap-1.5 mt-1">
                    <span className="text-[11px] font-mono text-slate-400">UID:</span>
                    <button
                      type="button"
                      onClick={handleCopyUid}
                      className="min-h-10 inline-flex items-center text-[11px] font-mono text-slate-600 hover:text-slate-900 underline cursor-pointer"
                    >
                      {copiedUid ? 'Copied!' : `${currentUser.uid.slice(0, 10)}...`}
                    </button>
                  </div>
                )}
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              {onForceSync && !isLocalUser && (
                <Button
                  variant="secondary"
                  size="sm"
                  className="!min-h-10"
                  icon={<RefreshCw className="w-4 h-4" />}
                  onClick={onForceSync}
                >
                  Sync Now
                </Button>
              )}
              <Button
                variant="outline"
                size="sm"
                className="!min-h-10"
                onClick={onLogin}
              >
                {isLocalUser ? 'Sign in with Google' : 'Switch Account'}
              </Button>
              <Button
                variant="outline"
                size="sm"
                className="!min-h-10"
                icon={<LogOut className="w-4 h-4" />}
                onClick={onLogout}
              >
                Sign Out
              </Button>
            </div>
          </div>
        ) : (
          <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div>
              <p className="text-sm font-semibold text-slate-900">Sign in with Google</p>
              <p className="text-xs text-slate-500 mt-0.5">
                Enable multi-device sync, cloud backup, and seamless Android sync.
              </p>
              {onOpenAuthDomainModal && (
                <button
                  type="button"
                  onClick={onOpenAuthDomainModal}
                  className="min-h-10 py-2 text-[11px] text-indigo-600 hover:text-indigo-800 underline font-medium mt-1 inline-flex items-center gap-1 text-left cursor-pointer"
                >
                  <span>Preview domain setup guide (Firebase Authorized Domains)</span>
                </button>
              )}
            </div>
            <button
              type="button"
              onClick={onLogin}
              className="min-h-10 inline-flex items-center justify-center gap-2 px-4 py-2 bg-slate-900 hover:bg-slate-800 text-white rounded-xl text-xs font-bold transition shadow-xs cursor-pointer shrink-0"
            >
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
                  d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z"
                />
                <path
                  fill="#EA4335"
                  d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z"
                />
              </svg>
              <span>Sign in with Google</span>
            </button>
          </div>
        )}

      </div>

      {/* 2. Preferences & Productivity */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs space-y-4">
        <h2 className="text-base font-bold text-slate-900 flex items-center gap-2">
          <Sliders className="w-4 h-4 text-slate-600" />
          <span>General Preferences</span>
        </h2>
        <div className="divide-y divide-slate-100 text-xs">
          <div className="py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3 sm:gap-4">
            <div>
              <p className="font-bold text-slate-800">Time Format</p>
              <p className="text-slate-500">Choose between 12-hour (5:00 PM) or 24-hour (17:00) time displays throughout the app</p>
            </div>
            <div
              role="group"
              aria-label="Time format"
              className="flex items-center gap-1 bg-slate-100 p-1 rounded-lg shrink-0 self-start sm:self-auto"
            >
              <button
                type="button"
                id="pref-time-format-12h"
                aria-pressed={timeFormat === '12h'}
                onClick={() => handleTimeFormatChange('12h')}
                className={`min-h-10 px-3 py-1.5 rounded-md font-semibold transition cursor-pointer whitespace-nowrap ${
                  timeFormat === '12h' ? 'bg-white text-slate-900 shadow-2xs font-bold' : 'text-slate-500 hover:text-slate-800'
                }`}
              >
                12-Hour
              </button>
              <button
                type="button"
                id="pref-time-format-24h"
                aria-pressed={timeFormat === '24h'}
                onClick={() => handleTimeFormatChange('24h')}
                className={`min-h-10 px-3 py-1.5 rounded-md font-semibold transition cursor-pointer whitespace-nowrap ${
                  timeFormat === '24h' ? 'bg-white text-slate-900 shadow-2xs font-bold' : 'text-slate-500 hover:text-slate-800'
                }`}
              >
                24-Hour
              </button>
            </div>
          </div>

          <div className="py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3 sm:gap-4">
            <div>
              <p className="font-bold text-slate-800">Week Start</p>
              <p className="text-slate-500">Choose whether calendar grids begin on Sunday or Monday</p>
            </div>
            <div
              role="group"
              aria-label="Week start"
              className="flex items-center gap-1 bg-slate-100 p-1 rounded-lg shrink-0 self-start sm:self-auto"
            >
              <button
                type="button"
                id="pref-week-start-sun"
                aria-pressed={weekStart === 'sun'}
                onClick={() => handleWeekStartChange('sun')}
                className={`min-h-10 px-3 py-1.5 rounded-md font-semibold transition cursor-pointer whitespace-nowrap ${
                  weekStart === 'sun' ? 'bg-white text-slate-900 shadow-2xs font-bold' : 'text-slate-500 hover:text-slate-800'
                }`}
              >
                Sunday
              </button>
              <button
                type="button"
                id="pref-week-start-mon"
                aria-pressed={weekStart === 'mon'}
                onClick={() => handleWeekStartChange('mon')}
                className={`min-h-10 px-3 py-1.5 rounded-md font-semibold transition cursor-pointer whitespace-nowrap ${
                  weekStart === 'mon' ? 'bg-white text-slate-900 shadow-2xs font-bold' : 'text-slate-500 hover:text-slate-800'
                }`}
              >
                Monday
              </button>
            </div>
          </div>

          <div className="py-3 flex items-center justify-between gap-4">
            <div>
              <p className="font-bold text-slate-800">Task reminders</p>
              <p className="text-slate-500">
                Notify via browser notifications while the app is open for tasks due in the next 24 hours
              </p>
            </div>
            <button
              type="button"
              id="pref-task-reminders-toggle"
              role="switch"
              aria-checked={taskReminders}
              aria-label="Task reminders"
              onClick={handleToggleTaskReminders}
              className="min-h-10 min-w-11 inline-flex items-center justify-center shrink-0 cursor-pointer"
            >
              <span
                className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors ${
                  taskReminders ? 'bg-emerald-600' : 'bg-slate-200'
                }`}
              >
                <span
                  className={`inline-block h-4 w-4 transform rounded-full bg-white shadow-xs transition-transform ${
                    taskReminders ? 'translate-x-6' : 'translate-x-1'
                  }`}
                />
              </span>
            </button>
          </div>

          {(() => {
            const permissionInfo = getNotificationPermissionInfo();
            return (
              <div className="py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2 sm:gap-4">
                <div>
                  <p className="font-bold text-slate-800">Notifications</p>
                  <p className="text-slate-500">
                    Browser permission covers both task and habit reminders while the app is open
                  </p>
                </div>
                <span
                  id="pref-notifications-permission"
                  className={`px-2.5 py-1 rounded-full text-xs font-semibold whitespace-nowrap self-start sm:self-auto shrink-0 ${
                    permissionInfo.state === 'granted'
                      ? 'bg-emerald-100 text-emerald-800'
                      : permissionInfo.state === 'denied'
                      ? 'bg-rose-100 text-rose-800'
                      : 'bg-slate-100 text-slate-700'
                  }`}
                >
                  {permissionInfo.label}
                </span>
              </div>
            );
          })()}
        </div>
      </div>

      {/* 3. Data Backup & Restore */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs space-y-4">
        <h2 className="text-base font-bold text-slate-900">Data Management & Backup</h2>
        <p className="text-xs text-slate-500">
          Export your complete productivity data as a standard JSON backup, or restore from a previous file.
        </p>

        <div className="flex items-center gap-3 flex-wrap pt-2">
          <Button
            variant="secondary"
            size="sm"
            className="!min-h-10"
            icon={<Download className="w-4 h-4" />}
            onClick={handleExportJson}
          >
            Export JSON Backup
          </Button>

          <Button
            id="settings-export-notes-md-btn"
            variant="secondary"
            size="sm"
            className="!min-h-10"
            icon={<Download className="w-4 h-4" />}
            onClick={() => exportNotesMarkdown(appData.notes || [])}
          >
            Export notes (Markdown)
          </Button>

          <Button
            id="settings-export-notes-json-btn"
            variant="secondary"
            size="sm"
            className="!min-h-10"
            icon={<Download className="w-4 h-4" />}
            onClick={() => exportNotesJson(appData.notes || [])}
          >
            Export notes (JSON)
          </Button>

          <Button
            variant="secondary"
            size="sm"
            className="!min-h-10"
            icon={<Upload className="w-4 h-4" />}
            onClick={() => fileInputRef.current?.click()}
          >
            Import JSON Backup
          </Button>

          {onLoadDemoData && (
            <Button
              variant="secondary"
              size="sm"
              className="!min-h-10"
              icon={<Database className="w-4 h-4" />}
              onClick={() => setConfirmAction('sample')}
            >
              Load Sample Data
            </Button>
          )}

          <input
            type="file"
            ref={fileInputRef}
            onChange={handleImportFile}
            accept=".json"
            className="hidden"
          />
        </div>
      </div>

      {/* 4. Advanced & System Diagnostics (Cleanly categorized) */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs space-y-4">
        <button
          type="button"
          onClick={() => setIsDiagnosticsOpen((prev) => !prev)}
          className="w-full min-h-10 flex items-center justify-between text-left cursor-pointer"
        >
          <div className="flex items-center gap-2 text-slate-800">
            <Info className="w-4 h-4 text-slate-500" />
            <h2 className="text-base font-bold">Advanced & Diagnostics</h2>
          </div>
          {isDiagnosticsOpen ? (
            <ChevronUp className="w-4 h-4 text-slate-400" />
          ) : (
            <ChevronDown className="w-4 h-4 text-slate-400" />
          )}
        </button>

        {isDiagnosticsOpen && (
          <div className="pt-2 space-y-3 text-xs">
            <div className="p-4 rounded-xl bg-slate-50/70 border border-slate-200/80 text-xs space-y-2.5">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-1">
                <span className="text-slate-500 flex items-center gap-1.5">
                  <Database className="w-3.5 h-3.5 text-slate-400" />
                  <span>Target Firestore Database:</span>
                </span>
                <span className="font-mono text-slate-800 font-semibold break-all">
                  {firebaseConfig.firestoreDatabaseId || '(default)'}
                </span>
              </div>
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-1">
                <span className="text-slate-500 flex items-center gap-1.5">
                  <ShieldCheck className="w-3.5 h-3.5 text-slate-400" />
                  <span>Cloud Project ID:</span>
                </span>
                <span className="font-mono text-slate-800">
                  {firebaseConfig.projectId || '—'}
                </span>
              </div>
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-1">
                <span className="text-slate-500">Last backup:</span>
                <span
                  id="diagnostics-last-backup"
                  className="text-slate-800 font-medium"
                  title={lastBackupAt || undefined}
                >
                  {lastBackupAt ? formatDiagnosticsDate(lastBackupAt) : 'Never'}
                </span>
              </div>
              {currentUser && !isLocalUser && (
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-1">
                  <span className="text-slate-500">Last cloud sync:</span>
                  <span id="diagnostics-last-cloud-sync" className="text-slate-800 font-medium">
                    {isCloudSynced
                      ? appData.lastUpdated
                        ? formatDiagnosticsDate(appData.lastUpdated)
                        : 'Connected'
                      : 'Not synced yet'}
                  </span>
                </div>
              )}
              {currentUser && !isLocalUser && (
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-1 pt-2 border-t border-slate-200/60">
                  <span className="text-slate-500">Firebase User UID:</span>
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-slate-700 truncate max-w-xs">{currentUser.uid}</span>
                    <button
                      type="button"
                      onClick={handleCopyUid}
                      className="min-h-10 px-2 inline-flex items-center text-indigo-600 hover:text-indigo-800 font-semibold cursor-pointer"
                    >
                      {copiedUid ? 'Copied' : 'Copy'}
                    </button>
                  </div>
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      {/* 4. Danger Zone (Clearly separated) */}
      {(() => {
        const isRealFirebaseUser = Boolean(
          currentUser && currentUser.isAnonymous !== true && !isLocalUser
        );
        const currentSummary = summarizeAppDataCounts(appData);
        const countsText = formatBackupCountsSummary(currentSummary);

        return (
          <>
            <div className="bg-rose-50/50 rounded-2xl border border-rose-200 p-6 shadow-xs space-y-4">
              <div className="flex items-center gap-2 text-rose-800">
                <AlertTriangle className="w-4 h-4" />
                <h2 className="text-base font-bold">Danger Zone</h2>
              </div>
              <p className="text-xs text-rose-700">
                Destructive actions that cannot be undone. Always export a JSON backup before resetting or deleting your data.
              </p>

              <div className="flex flex-wrap items-center gap-3">
                <Button
                  variant="danger"
                  size="sm"
                  className="!min-h-10"
                  icon={<Trash2 className="w-4 h-4" />}
                  onClick={() => setConfirmAction('reset')}
                >
                  Reset All Local Data
                </Button>

                {isRealFirebaseUser && (
                  <Button
                    id="settings-delete-account-btn"
                    variant="danger"
                    size="sm"
                    className="!min-h-10"
                    icon={<Trash2 className="w-4 h-4" />}
                    onClick={() => {
                      setDeleteAccountError(null);
                      setConfirmAction('deleteAccount');
                    }}
                  >
                    Delete my account and cloud data
                  </Button>
                )}
              </div>
            </div>

            {confirmAction === 'sample' && onLoadDemoData && (
              <SettingsConfirmDialog
                isOpen={true}
                title="Replace your current data with sample data?"
                description={`You currently have ${countsText}.`}
                confirmLabel="Replace with sample data"
                onDownloadBackupFirst={() => exportAppDataJson(appData)}
                onCancel={() => setConfirmAction(null)}
                onConfirm={() => {
                  onLoadDemoData();
                  setConfirmAction(null);
                }}
              />
            )}

            {confirmAction === 'reset' && (
              <SettingsConfirmDialog
                isOpen={true}
                title="Reset all local data?"
                description={[
                  'This will delete all your data and leave the app empty. Sample data is not reloaded.',
                  ...(isRealFirebaseUser ? ['Your cloud copy will be emptied too.'] : []),
                  `You currently have ${countsText}.`,
                ].join(' ')}
                confirmLabel="Delete all data"
                onDownloadBackupFirst={() => exportAppDataJson(appData)}
                onCancel={() => setConfirmAction(null)}
                onConfirm={() => {
                  onResetData();
                  setConfirmAction(null);
                }}
              />
            )}

            {confirmAction === 'deleteAccount' && isRealFirebaseUser && currentUser && (
              <SettingsConfirmDialog
                isOpen={true}
                title="Delete your account and cloud data?"
                description={`This permanently deletes your Firebase account, Firestore cloud copy, and local browser data. You currently have ${countsText}.`}
                confirmLabel="Delete account and cloud data"
                requireTypedConfirmation="DELETE"
                errorMessage={deleteAccountError}
                isSubmitting={isDeletingAccount}
                onDownloadBackupFirst={() => exportAppDataJson(appData)}
                onCancel={() => {
                  setDeleteAccountError(null);
                  setConfirmAction(null);
                }}
                onConfirm={async () => {
                  setIsDeletingAccount(true);
                  setDeleteAccountError(null);
                  try {
                    const deleteFn = onDeleteCloudAccount || deleteCloudUserData;
                    await deleteFn(currentUser.uid);
                    clearLocalData();
                    setConfirmAction(null);
                    showStatus('Your account and cloud data have been deleted.', 'success', 4000);
                  } catch (err: any) {
                    const msg =
                      err?.code === 'auth/requires-recent-login'
                        ? 'For your security, please sign in again and retry deleting your account.'
                        : err?.message || 'Could not delete account. Please try again.';
                    setDeleteAccountError(msg);
                    showStatus(msg, 'error', 4000);
                  } finally {
                    setIsDeletingAccount(false);
                  }
                }}
              />
            )}
          </>
        );
      })()}

      {/* Restore Confirmation Dialog */}
      {pendingRestore && (
        <RestoreConfirmDialog
          isOpen={true}
          incomingSummary={pendingRestore.summary}
          currentSummary={summarizeAppDataCounts(appData)}
          onDownloadBackupFirst={() => exportAppDataJson(appData)}
          onCancel={() => setPendingRestore(null)}
          onConfirmReplace={() => {
            onRestoreData(pendingRestore.data);
            showStatus(
              pendingRestore.repaired
                ? 'Data imported with integrity repairs.'
                : 'Data imported successfully!',
              'success',
              3000
            );
            setPendingRestore(null);
          }}
        />
      )}

      {/* 5. About LifeTrack Hub */}
      <div className="text-center py-4 text-xs text-slate-400">
        LifeTrack Hub · Personal Operating System · Multiplatform Sync
      </div>
    </div>
  );
};
