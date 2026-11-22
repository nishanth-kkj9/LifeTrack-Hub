import { UserAppData, Task, Transaction, Habit, DailyLifeMetric, QuickNote } from '../types/index.ts';
import { sanitizeUserAppData } from './firebase.ts';
import { isActive } from './entity.ts';
import { getLocalDateString } from './dateUtils.ts';
import { getHabitStats } from './habitScoring.ts';
import { extractTags } from './noteFormat.ts';
import { safeNoteText, safeNoteCategory, getNoteDisplayTimestamp } from './noteUtils.ts';

/**
 * Triggers browser download of text content as file
 */
export function downloadFile(filename: string, content: string, mimeType: string) {
  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

/**
 * SECURITY: neutralize CSV formula injection. Cells starting with = + - @ (or tab/CR)
 * are executed as formulas by Excel/Sheets; prefixing a single quote forces literal text.
 */
function sanitizeCsvCell(value: string): string {
  return /^[=+\-@\t\r]/.test(value) ? `'${value}` : value;
}

/**
 * Converts array of object records to CSV format string
 */
export function convertToCsv(records: Record<string, unknown>[]): string {
  if (!records || records.length === 0) return '';
  const headers = Object.keys(records[0]);
  const csvRows: string[] = [];

  // Header row
  csvRows.push(headers.map((h) => `"${h.replace(/"/g, '""')}"`).join(','));

  // Data rows
  records.forEach((row) => {
    const values = headers.map((header) => {
      const val = row[header];
      if (val === null || val === undefined) return '""';
      if (typeof val === 'object') return `"${JSON.stringify(val).replace(/"/g, '""')}"`;
      return `"${sanitizeCsvCell(String(val)).replace(/"/g, '""')}"`;
    });
    csvRows.push(values.join(','));
  });

  return csvRows.join('\n');
}

/**
 * Export full application data backup as JSON file
 */
export function exportAppDataJson(appData: UserAppData) {
  const dateStr = getLocalDateString();
  const filename = `LifeTrack_Hub_Backup_${dateStr}.json`;
  const activeSnapshot: UserAppData = {
    ...appData,
    tasks: (appData.tasks || []).filter(isActive),
    transactions: (appData.transactions || []).filter(isActive),
    ...(appData.recurringTransactions !== undefined
      ? { recurringTransactions: appData.recurringTransactions.filter(isActive) }
      : {}),
    exams: (appData.exams || []).filter(isActive),
    habits: (appData.habits || []).filter(isActive),
    notes: (appData.notes || []).filter(isActive),
    dailyMetrics: (appData.dailyMetrics || []).filter(isActive),
  };
  const jsonContent = JSON.stringify(activeSnapshot, null, 2);
  downloadFile(filename, jsonContent, 'application/json');
}

/**
 * Export Habits history to CSV
 */
export function exportHabitsCsv(habits: Habit[], todayStr: string = getLocalDateString()) {
  const records = (habits || []).filter(isActive).map((h) => {
    let createdAtIso = '';
    if (typeof h.createdAt === 'number' && Number.isFinite(h.createdAt)) {
      const dt = new Date(h.createdAt);
      if (!Number.isNaN(dt.getTime())) {
        createdAtIso = dt.toISOString();
      }
    }

    const stats = getHabitStats(h, todayStr);
    const vacationSummary = Array.isArray(h.vacationPeriods)
      ? h.vacationPeriods
          .filter((v) => v && v.startDate && v.endDate)
          .map((v) =>
            v.reason ? `${v.startDate}..${v.endDate} (${v.reason})` : `${v.startDate}..${v.endDate}`
          )
          .join('; ')
      : '';
    const notesSummary =
      h.notes && typeof h.notes === 'object' && !Array.isArray(h.notes)
        ? Object.entries(h.notes)
            .filter(([, text]) => typeof text === 'string' && text.trim().length > 0)
            .sort(([a], [b]) => a.localeCompare(b))
            .map(([d, text]) => `${d}: ${text}`)
            .join(' | ')
        : '';

    return {
      ID: h.id,
      Name: h.name,
      Category: h.category || 'General',
      TargetDaysPerWeek: h.targetDaysPerWeek,
      CurrentStreak: stats.currentStreak,
      BestStreak: stats.bestStreak,
      CompletedCount: h.completedDates?.length || 0,
      CompletedDates: (h.completedDates || []).join('; '),
      ScheduleType: h.scheduleType || 'daily',
      VacationPeriods: vacationSummary,
      Notes: notesSummary,
      CreatedAt: createdAtIso,
    };
  });

  const csv = convertToCsv(records);
  downloadFile(`LifeTrack_Habits_${todayStr}.csv`, csv, 'text/csv;charset=utf-8;');
}

/**
 * Export Tasks to CSV
 */
export function exportTasksCsv(tasks: Task[]) {
  const dateStr = getLocalDateString();
  const records = (tasks || []).filter(isActive).map((t) => ({
    ID: t.id,
    Title: t.title,
    Category: t.category,
    Priority: t.priority,
    DueDate: t.dueDate,
    DueTime: t.dueTime || '',
    Status: t.completed ? 'Completed' : 'Pending',
    EstimatedMinutes: t.estimatedMinutes || 0,
    Starred: t.isStarred ? 'Yes' : 'No',
    SubtaskCount: t.subtasks?.length || 0,
    Tags: (t.tags || []).join('; '),
    CreatedAt: new Date(t.createdAt).toISOString(),
  }));

  const csv = convertToCsv(records);
  downloadFile(`LifeTrack_Tasks_${dateStr}.csv`, csv, 'text/csv;charset=utf-8;');
}

/**
 * Export Transactions to CSV
 */
export function exportTransactionsCsv(transactions: Transaction[]) {
  const dateStr = getLocalDateString();
  const records = (transactions || []).filter(isActive).map((tx) => ({
    ID: tx.id,
    Title: tx.title,
    Type: tx.type,
    Amount: tx.amount,
    Category: tx.category,
    Date: tx.date,
    PaymentMethod: tx.paymentMethod,
    Notes: tx.notes || '',
    CreatedAt: new Date(tx.createdAt).toISOString(),
  }));

  const csv = convertToCsv(records);
  downloadFile(`LifeTrack_Transactions_${dateStr}.csv`, csv, 'text/csv;charset=utf-8;');
}

/**
 * Export Daily Life Metrics to CSV
 */
export function exportDailyMetricsCsv(metrics: DailyLifeMetric[]) {
  const dateStr = getLocalDateString();
  const records = (metrics || []).filter(isActive).map((m) => ({
    ID: m.id,
    Date: m.date,
    SleepHours: m.sleepHours ?? '',
    SleepQuality: m.sleepQuality ?? '',
    EnergyLevel: m.energyLevel ?? '',
    MoodLevel: m.moodLevel ?? '',
    StressLevel: m.stressLevel ?? '',
    WaterLitres: m.waterLitres ?? '',
    StepsCount: m.stepsCount ?? '',
    FocusHours: m.focusHours ?? '',
    WorkoutDone: m.workoutDone === true ? 'Yes' : m.workoutDone === false ? 'No' : '',
    JournalNotes: m.journalNotes || '',
    UpdatedAt: typeof m.updatedAt === 'number' && Number.isFinite(m.updatedAt) ? new Date(m.updatedAt).toISOString() : '',
  }));

  const csv = convertToCsv(records);
  downloadFile(`LifeTrack_DailyMetrics_${dateStr}.csv`, csv, 'text/csv;charset=utf-8;');
}

/**
 * Formats active (non-tombstoned) notes into a single Markdown document with
 * "## Title" + metadata + verbatim content per note (no destructive escaping).
 */
export function formatNotesMarkdown(notes: QuickNote[]): string {
  const active = (notes || []).filter(isActive);
  if (active.length === 0) return '';

  return active
    .map((n) => {
      const title =
        safeNoteText(n.title).replace(/\r?\n/g, ' ').trim() || 'Untitled';
      const content = safeNoteText(n.content);
      const metaParts: string[] = [
        `Category: ${safeNoteCategory(n.category)}`,
      ];
      if (n.pinned) metaParts.push('Pinned: Yes');
      if (n.archived) metaParts.push('Archived: Yes');

      const displayTs = getNoteDisplayTimestamp(n);
      if (displayTs > 0) {
        metaParts.push(`Updated: ${new Date(displayTs).toISOString()}`);
      }
      if (typeof n.createdAt === 'number' && Number.isFinite(n.createdAt) && n.createdAt > 0) {
        metaParts.push(`Created: ${new Date(n.createdAt).toISOString()}`);
      }

      const tags = extractTags(content);
      if (tags.length > 0) {
        metaParts.push(`Tags: ${tags.map((t) => `#${t}`).join(', ')}`);
      }

      const sections = [`## ${title}`, metaParts.join(' | ')];
      if (content.length > 0) {
        sections.push(content);
      }
      return sections.join('\n\n');
    })
    .join('\n\n---\n\n');
}

/**
 * Formats active (non-tombstoned) notes as clean JSON without destructive escaping.
 */
export function formatNotesJson(notes: QuickNote[]): string {
  const active = (notes || []).filter(isActive);
  return JSON.stringify(active, null, 2);
}

/**
 * Export all active notes as a single Markdown file.
 */
export function exportNotesMarkdown(notes: QuickNote[]) {
  const dateStr = getLocalDateString();
  const md = formatNotesMarkdown(notes);
  downloadFile(`LifeTrack_Notes_${dateStr}.md`, md, 'text/markdown;charset=utf-8;');
}

/**
 * Export all active notes as a JSON file.
 */
export function exportNotesJson(notes: QuickNote[]) {
  const dateStr = getLocalDateString();
  const json = formatNotesJson(notes);
  downloadFile(`LifeTrack_Notes_${dateStr}.json`, json, 'application/json');
}

export const MAX_BACKUP_FILE_BYTES = 2 * 1024 * 1024;

export interface BackupDataCounts {
  tasks: number;
  habits: number;
  notes: number;
  transactions: number;
  exams: number;
  dailyMetrics: number;
}

export interface PreparedRestoreResult {
  data: UserAppData;
  repaired: boolean;
  summary: BackupDataCounts;
}

export function summarizeAppDataCounts(data?: Partial<UserAppData> | null): BackupDataCounts {
  return {
    tasks: (data?.tasks || []).filter(isActive).length,
    habits: (data?.habits || []).filter(isActive).length,
    notes: (data?.notes || []).filter(isActive).length,
    transactions: (data?.transactions || []).filter(isActive).length,
    exams: (data?.exams || []).filter(isActive).length,
    dailyMetrics: (data?.dailyMetrics || []).filter(isActive).length,
  };
}

export function formatBackupCountsSummary(counts: BackupDataCounts): string {
  return [
    `${counts.tasks} ${counts.tasks === 1 ? 'task' : 'tasks'}`,
    `${counts.habits} ${counts.habits === 1 ? 'habit' : 'habits'}`,
    `${counts.notes} ${counts.notes === 1 ? 'note' : 'notes'}`,
    `${counts.transactions} ${counts.transactions === 1 ? 'transaction' : 'transactions'}`,
    `${counts.exams} ${counts.exams === 1 ? 'exam' : 'exams'}`,
    `${counts.dailyMetrics} ${counts.dailyMetrics === 1 ? 'daily log' : 'daily logs'}`,
  ].join(', ');
}

function readFileAsText(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    if (typeof FileReader === 'undefined') {
      if (typeof file.text === 'function') {
        file.text().then(resolve, () => reject(new Error('Could not read that file. Please try again.')));
        return;
      }
      reject(new Error('Could not read that file. Please try again.'));
      return;
    }

    const reader = new FileReader();
    reader.onload = (e) => {
      resolve(typeof e.target?.result === 'string' ? e.target.result : '');
    };
    reader.onerror = () => {
      reject(new Error('Could not read that file. Please try again.'));
    };
    reader.readAsText(file);
  });
}

/**
 * Shared backup preparation helper for Insights restore & Settings import:
 * - Enforces a 2 MB file size limit
 * - Rejects malformed JSON with a friendly message ("That file isn't valid JSON")
 * - Sanitizes structure and rejects empty backups ("This file has no LifeTrack data")
 * - Returns sanitized data + active item counts summary
 */
export async function prepareRestore(file: File): Promise<PreparedRestoreResult> {
  if (!file) {
    throw new Error('No backup file was selected.');
  }
  if (file.size > MAX_BACKUP_FILE_BYTES) {
    throw new Error('That backup file is too large (limit is 2 MB).');
  }

  const raw = await readFileAsText(file);

  let parsed: unknown;
  try {
    parsed = JSON.parse(raw);
  } catch {
    throw new Error("That file isn't valid JSON");
  }

  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    throw new Error("That file isn't valid JSON");
  }

  const { data, repaired } = sanitizeUserAppData(parsed);
  const summary = summarizeAppDataCounts(data);
  const totalItems =
    summary.tasks +
    summary.habits +
    summary.notes +
    summary.transactions +
    summary.exams +
    summary.dailyMetrics;

  if (totalItems === 0) {
    throw new Error('This file has no LifeTrack data');
  }

  return { data, repaired, summary };
}

/**
 * Imports JSON backup file and parses as UserAppData
 */
export async function parseAppDataJsonFile(file: File): Promise<UserAppData> {
  const { data } = await prepareRestore(file);
  return data;
}
