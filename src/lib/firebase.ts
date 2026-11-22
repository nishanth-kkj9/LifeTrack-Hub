import { initializeApp, getApps, getApp } from 'firebase/app';
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged,
  deleteUser,
  User,
} from 'firebase/auth';
import {
  getFirestore,
  initializeFirestore,
  collection,
  doc,
  setDoc,
  getDoc,
  getDocs,
  deleteDoc,
  onSnapshot,
  Firestore,
} from 'firebase/firestore';
import firebaseConfig from '../../firebase-applet-config.json';
export { firebaseConfig };
import {
  UserAppData,
  Task,
  Transaction,
  RecurringTransaction,
  ExamReminder,
  Habit,
  VacationPeriod,
  QuickNote,
  BudgetSettings,
  DailyLifeMetric,
} from '../types/index.ts';
import { INITIAL_VTU_PROFILE } from './vtuData.ts';
import { getLocalDateOffset, getLocalDateString } from './dateUtils.ts';
import { purgeOldTombstones } from './entity.ts';

export enum OperationType {
  CREATE = 'create',
  UPDATE = 'update',
  DELETE = 'delete',
  LIST = 'list',
  GET = 'get',
  WRITE = 'write',
}

export interface FirestoreErrorInfo {
  error: string;
  operationType: OperationType;
  path: string | null;
  authInfo: {
    userId?: string | null;
    email?: string | null;
    emailVerified?: boolean | null;
    isAnonymous?: boolean | null;
    tenantId?: string | null;
    providerInfo?: {
      providerId?: string | null;
      email?: string | null;
    }[];
  };
}

export function handleFirestoreError(
  error: unknown,
  operationType: OperationType,
  path: string | null
): never {
  // SECURITY: never embed user PII (email/uid) into thrown error strings —
  // they surface in UI toasts, console logs and crash reports.
  const message = error instanceof Error ? error.message : String(error);
  console.error(`Firestore Error [${operationType}] ${path ?? '(unknown path)'}:`, message);
  throw new Error(`Firestore ${operationType} failed: ${message}`);
}

const app = getApps().length === 0 ? initializeApp(firebaseConfig) : getApp();

export const auth = getAuth(app);
export const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: 'select_account' });

function initFirestoreDb(): Firestore {
  const databaseId = firebaseConfig.firestoreDatabaseId || undefined;
  try {
    return initializeFirestore(app, { ignoreUndefinedProperties: true }, databaseId);
  } catch {
    return databaseId ? getFirestore(app, databaseId) : getFirestore(app);
  }
}

export const db: Firestore = initFirestoreDb();

function isPlainObject(value: unknown): value is Record<string, unknown> {
  if (value === null || typeof value !== 'object' || Array.isArray(value)) {
    return false;
  }
  const proto = Object.getPrototypeOf(value);
  return proto === Object.prototype || proto === null;
}

/**
 * Recursively removes `undefined` keys from plain objects and normalizes any `undefined`
 * array elements to `null` while preserving all `null` values and array lengths.
 */
export function stripUndefined<T>(obj: T): T {
  if (obj === null || typeof obj !== 'object') {
    return obj;
  }
  if (Array.isArray(obj)) {
    return obj.map((item) => (item === undefined ? null : stripUndefined(item))) as unknown as T;
  }
  if (!isPlainObject(obj)) {
    return obj;
  }
  const cleaned: Record<string, unknown> = {};
  for (const [key, value] of Object.entries(obj)) {
    if (value !== undefined) {
      cleaned[key] = stripUndefined(value);
    }
  }
  return cleaned as T;
}

export const LOCAL_STORAGE_KEY = 'lifetrack_app_data_v1';
export const LEGACY_STORAGE_KEY = 'lifetrack_hub_local_data_v1';

export function clearLocalData(): void {
  try {
    localStorage.removeItem(LOCAL_STORAGE_KEY);
    localStorage.removeItem(LEGACY_STORAGE_KEY);
    localStorage.removeItem('lifetrack_local_user');
  } catch (e) {
    console.warn('Failed to clear local storage:', e);
  }
}

export const INITIAL_DATA: UserAppData = {
  tasks: [
    {
      id: 'task-1',
      title: 'Submit Calculus Assignment 4',
      description: 'Finish problems 12 through 20 on multivariable integration.',
      category: 'study',
      priority: 'high',
      dueDate: getLocalDateOffset(1),
      dueTime: '18:00',
      completed: false,
      subtasks: [
        { id: 'st-1', title: 'Review double integrals theorem', completed: true, estimatedMinutes: 20 },
        { id: 'st-2', title: 'Solve problems 12 to 16', completed: false, estimatedMinutes: 45 },
        { id: 'st-3', title: 'Typeset or scan solutions to PDF', completed: false, estimatedMinutes: 15 },
      ],
      createdAt: Date.now() - 3600000,
    },
    {
      id: 'task-2',
      title: 'Pay Apartment Electricity & Internet Bill',
      description: 'Check billing portal and send transfer before late fee kicks in.',
      category: 'finance',
      priority: 'urgent',
      dueDate: getLocalDateString(),
      dueTime: '20:00',
      completed: false,
      subtasks: [
        { id: 'st-4', title: 'Verify meter reading amount', completed: true, estimatedMinutes: 5 },
        { id: 'st-5', title: 'Execute bank online payment', completed: false, estimatedMinutes: 5 },
      ],
      createdAt: Date.now() - 7200000,
    },
    {
      id: 'task-3',
      title: 'Prepare flashcards for Biology midterm',
      description: 'Cellular respiration, photosynthesis cycle, and enzyme kinetics.',
      category: 'study',
      priority: 'medium',
      dueDate: getLocalDateOffset(2),
      completed: false,
      subtasks: [
        { id: 'st-6', title: 'Digest chapter 8 summary', completed: true, estimatedMinutes: 30 },
        { id: 'st-7', title: 'Generate 25 Anki digital flashcards', completed: false, estimatedMinutes: 30 },
      ],
      createdAt: Date.now() - 14400000,
    },
    {
      id: 'task-4',
      title: 'Grocery restock: Protein, produce, oats',
      description: 'Weekly healthy meal-prep essentials.',
      category: 'personal',
      priority: 'low',
      dueDate: getLocalDateOffset(1),
      completed: true,
      completedAt: Date.now() - 1800000,
      subtasks: [
        { id: 'st-8', title: 'Check fridge inventory', completed: true, estimatedMinutes: 5 },
        { id: 'st-9', title: 'Buy spinach, chicken breast, Greek yogurt', completed: true, estimatedMinutes: 25 },
      ],
      createdAt: Date.now() - 28800000,
    }
  ],
  transactions: [
    {
      id: 'tx-1',
      title: 'Part-time Tutoring Stipend',
      amount: 450,
      type: 'income',
      category: 'Salary & Wages',
      date: getLocalDateOffset(-2),
      paymentMethod: 'Bank Transfer',
      notes: 'Bi-weekly calculus tutoring sessions payout',
      createdAt: Date.now() - 2 * 86400000,
    },
    {
      id: 'tx-2',
      title: 'Monthly Textbooks & Lab Workbook',
      amount: 78.50,
      type: 'expense',
      category: 'Books & Supplies',
      date: getLocalDateOffset(-3),
      paymentMethod: 'Card',
      notes: 'Required lab manual for Chemistry',
      createdAt: Date.now() - 3 * 86400000,
    },
    {
      id: 'tx-3',
      title: 'Weekly Grocery Haul',
      amount: 64.20,
      type: 'expense',
      category: 'Groceries',
      date: getLocalDateOffset(-1),
      paymentMethod: 'Card',
      notes: 'Weekly fresh food supplies',
      createdAt: Date.now() - 86400000,
    },
    {
      id: 'tx-4',
      title: 'Campus Dining Lunch & Coffee',
      amount: 14.75,
      type: 'expense',
      category: 'Food & Dining',
      date: getLocalDateString(),
      paymentMethod: 'Online Wallet',
      notes: 'Library study session fuel',
      createdAt: Date.now() - 10000000,
    },
  ],
  budget: {
    monthlyBudget: 800,
    savingsGoal: 200,
  },
  exams: [
    {
      id: 'exam-1',
      subject: 'Data Structures & Algorithms',
      courseCode: 'CS 210',
      examDate: getLocalDateOffset(4),
      examTime: '09:00',
      roomOrVenue: 'Hall B - Tech Center',
      targetScore: '92% (A)',
      status: 'studying',
      topics: [
        { id: 'top-1', title: 'Binary Search Trees & AVL rotations', completed: true },
        { id: 'top-2', title: 'Graph Traversals (BFS, DFS, Dijkstra)', completed: true },
        { id: 'top-3', title: 'Dynamic Programming (Knapsack, Memoization)', completed: false },
        { id: 'top-4', title: 'Hash Table Collisions & Time Complexity', completed: false },
      ],
      createdAt: Date.now() - 86400000,
    },
    {
      id: 'exam-2',
      subject: 'General Chemistry II',
      courseCode: 'CHEM 102',
      examDate: getLocalDateOffset(9),
      examTime: '13:30',
      roomOrVenue: 'Science Annex 104',
      targetScore: '88% (A-)',
      status: 'reviewing',
      topics: [
        { id: 'top-5', title: 'Chemical Equilibrium & Le Chatelier', completed: true },
        { id: 'top-6', title: 'Acid-Base Titrations & Buffers', completed: true },
        { id: 'top-7', title: 'Thermodynamics & Gibbs Free Energy', completed: false },
      ],
      createdAt: Date.now() - 2 * 86400000,
    },
    {
      id: 'exam-3',
      subject: 'Microeconomics Principles',
      courseCode: 'ECON 101',
      examDate: getLocalDateOffset(14),
      examTime: '11:00',
      roomOrVenue: 'Online LMS Lockdown Browser',
      targetScore: '95% (A+)',
      status: 'not_started',
      topics: [
        { id: 'top-8', title: 'Supply, Demand, and Price Elasticity', completed: false },
        { id: 'top-9', title: 'Consumer Surplus & Deadweight Loss', completed: false },
        { id: 'top-10', title: 'Monopolies and Oligopoly Game Theory', completed: false },
      ],
      createdAt: Date.now() - 3 * 86400000,
    },
  ],
  habits: [
    {
      id: 'habit-1',
      name: 'Active Study (2+ Hours)',
      category: 'Study',
      targetDaysPerWeek: 6,
      completedDates: [
        getLocalDateOffset(-3),
        getLocalDateOffset(-2),
        getLocalDateOffset(-1),
        getLocalDateString(),
      ],
      streak: 4,
      bestStreak: 12,
      createdAt: Date.now() - 10 * 86400000,
    },
    {
      id: 'habit-2',
      name: 'Track Every Dollar Spent',
      category: 'Finance',
      targetDaysPerWeek: 7,
      completedDates: [
        getLocalDateOffset(-2),
        getLocalDateOffset(-1),
        getLocalDateString(),
      ],
      streak: 3,
      bestStreak: 21,
      createdAt: Date.now() - 15 * 86400000,
    },
    {
      id: 'habit-3',
      name: 'Physical Workout / 7K Steps',
      category: 'Health',
      targetDaysPerWeek: 5,
      completedDates: [
        getLocalDateOffset(-1),
        getLocalDateString(),
      ],
      streak: 2,
      bestStreak: 7,
      createdAt: Date.now() - 8 * 86400000,
    },
    {
      id: 'habit-4',
      name: 'Drink 2 Liters Water',
      category: 'Health',
      targetDaysPerWeek: 7,
      completedDates: [
        getLocalDateOffset(-1),
        getLocalDateString(),
      ],
      streak: 2,
      bestStreak: 14,
      createdAt: Date.now() - 12 * 86400000,
    },
  ],
  notes: [
    {
      id: 'note-1',
      title: 'Calculus Integration by Parts Formula',
      content: '∫ u dv = uv - ∫ v du.\nLIATE rule for choosing u:\nL: Logarithmic\nI: Inverse trigonometric\nA: Algebraic\nT: Trigonometric\nE: Exponential',
      category: 'Formulas',
      pinned: true,
      updatedAt: Date.now() - 86400000,
    },
    {
      id: 'note-2',
      title: '50/30/20 Budgeting Rule',
      content: '• 50% Needs (Rent, utilities, basic groceries)\n• 30% Wants (Dining out, entertainment, shopping)\n• 20% Financial Goals (Emergency savings, tuition debt repayment)',
      category: 'Finance',
      pinned: true,
      updatedAt: Date.now() - 172800000,
    }
  ],
  vtuProfile: INITIAL_VTU_PROFILE,
  version: 1,
  lastUpdated: Date.now(),
};

export const EMPTY_USER_DATA: UserAppData = {
  tasks: [],
  transactions: [],
  budget: {
    monthlyBudget: 0,
    savingsGoal: 0,
  },
  exams: [],
  habits: [],
  notes: [],
  vtuProfile: INITIAL_VTU_PROFILE,
  version: 1,
  lastUpdated: 0,
};

/**
 * Known seed item IDs shipped with demo sample data.
 */
export const SEED_IDS = new Set<string>([
  'task-1', 'task-2', 'task-3', 'task-4',
  'tx-1', 'tx-2', 'tx-3', 'tx-4',
  'exam-1', 'exam-2', 'exam-3',
  'habit-1', 'habit-2', 'habit-3', 'habit-4',
  'note-1', 'note-2',
  'top-1', 'top-2', 'top-3', 'top-4', 'top-5', 'top-6', 'top-7', 'top-8', 'top-9', 'top-10',
  'st-1', 'st-2', 'st-3', 'st-4', 'st-5', 'st-6', 'st-7', 'st-8', 'st-9'
]);

/**
 * Checks if the dataset contains genuine user-created content (items with non-seed IDs).
 * Toggling completion state on a demo item does NOT classify it as user-created.
 */
export function hasUserCreatedContent(data: UserAppData | null | undefined): boolean {
  if (!data) return false;
  const hasTask = Array.isArray(data.tasks) && data.tasks.some((t) => t && t.id && !t.deletedAt && !SEED_IDS.has(t.id));
  const hasTx = Array.isArray(data.transactions) && data.transactions.some((tx) => tx && tx.id && !tx.deletedAt && !SEED_IDS.has(tx.id));
  const hasRecurring = Array.isArray(data.recurringTransactions) && data.recurringTransactions.some((r) => r && r.id && !r.deletedAt && !SEED_IDS.has(r.id));
  const hasExam = Array.isArray(data.exams) && data.exams.some((e) => e && e.id && !e.deletedAt && !SEED_IDS.has(e.id));
  const hasHabit = Array.isArray(data.habits) && data.habits.some((h) => h && h.id && !h.deletedAt && !SEED_IDS.has(h.id));
  const hasNote = Array.isArray(data.notes) && data.notes.some((n) => n && n.id && !n.deletedAt && !SEED_IDS.has(n.id));
  const hasMetric = Array.isArray(data.dailyMetrics) && data.dailyMetrics.some((m) => m && !m.deletedAt);
  return hasTask || hasTx || hasRecurring || hasExam || hasHabit || hasNote || hasMetric;
}

/**
 * Merges two entity arrays by ID keeping the item with the newer updatedAt timestamp.
 * Preserves recent tombstones (deletedAt) so stale devices observe deletions,
 * and garbage-collects tombstones older than 30 days.
 */
export function mergeArraysById<T extends { id: string; updatedAt?: number; deletedAt?: number }>(
  cloudItems: T[] = [],
  localItems: T[] = [],
  now: number = Date.now()
): T[] {
  const map = new Map<string, T>();

  for (const item of cloudItems) {
    if (item && item.id) {
      map.set(item.id, item);
    }
  }

  for (const localItem of localItems) {
    if (localItem && localItem.id) {
      const existing = map.get(localItem.id);
      if (!existing) {
        map.set(localItem.id, localItem);
      } else {
        const localTime = localItem.updatedAt || 0;
        const cloudTime = existing.updatedAt || 0;
        if (localTime > cloudTime) {
          map.set(localItem.id, localItem);
        } else if (localTime === cloudTime && localItem.deletedAt && !existing.deletedAt) {
          map.set(localItem.id, localItem);
        }
      }
    }
  }

  return purgeOldTombstones(Array.from(map.values()), now);
}

/**
 * Merges cloud snapshot and local data without replacing whole arrays with stale copies.
 */
export function mergeUserAppData(cloudData: UserAppData, localData: UserAppData, now: number = Date.now()): UserAppData {
  const isLocalNewer = (localData.lastUpdated || 0) > (cloudData.lastUpdated || 0);
  const hasRecurring =
    cloudData.recurringTransactions !== undefined || localData.recurringTransactions !== undefined;
  return {
    ...cloudData,
    tasks: mergeArraysById(cloudData.tasks, localData.tasks, now),
    transactions: mergeArraysById(cloudData.transactions, localData.transactions, now),
    ...(hasRecurring
      ? {
          recurringTransactions: mergeArraysById(
            cloudData.recurringTransactions || [],
            localData.recurringTransactions || [],
            now
          ),
        }
      : {}),
    exams: mergeArraysById(cloudData.exams, localData.exams, now),
    habits: mergeArraysById(cloudData.habits, localData.habits, now),
    notes: mergeArraysById(cloudData.notes, localData.notes, now),
    dailyMetrics: mergeArraysById(cloudData.dailyMetrics || [], localData.dailyMetrics || [], now),
    budget: isLocalNewer ? localData.budget : cloudData.budget,
    vtuProfile: isLocalNewer ? localData.vtuProfile : cloudData.vtuProfile,
    masterPlan: isLocalNewer ? localData.masterPlan : cloudData.masterPlan,
    version: Math.max(cloudData.version || 1, localData.version || 1),
    lastUpdated: Math.max(cloudData.lastUpdated || 0, localData.lastUpdated || 0),
  };
}

/**
 * Demo/sample dataset. NEVER auto-loaded as the default app state anymore:
 * fresh users start empty, and sample data is an explicit user action
 * (Settings → Data Management → "Load Sample Data"). This prevents fictional
 * tasks/transactions from being silently seeded into a signed-in user's cloud doc.
 */
export function getDemoData(): UserAppData {
  return INITIAL_DATA;
}

/**
 * Defensive sanitizer for persisted/imported app data.
 * Coerces required shapes, ensures updatedAt is populated on items, and ensures version number.
 */
export function sanitizeUserAppData(input: any): { data: UserAppData; repaired: boolean } {
  let repaired = false;
  const src = input && typeof input === 'object' ? input : {};

  const cleanArray = <T,>(v: any, ok: (item: any) => boolean, assignDefaults?: (item: any) => any): T[] => {
    if (!Array.isArray(v)) {
      repaired = true;
      return [];
    }
    const out: T[] = [];
    for (const item of v) {
      if (ok(item)) {
        out.push(assignDefaults ? assignDefaults(item) : item);
      } else {
        repaired = true;
      }
    }
    return out;
  };

  const isRecord = (x: unknown): x is Record<string, any> => x !== null && typeof x === 'object';

  const tasks = cleanArray<Task>(
    src.tasks,
    (t) => isRecord(t) && typeof t.id === 'string' && typeof t.title === 'string',
    (t) => ({
      ...t,
      subtasks: Array.isArray(t.subtasks) ? t.subtasks : (repaired = true, []),
      updatedAt: typeof t.updatedAt === 'number' ? t.updatedAt : 0,
    })
  );

  const YMD_RE = /^\d{4}-\d{2}-\d{2}$/;

  const transactions = cleanArray<Transaction>(
    src.transactions,
    (t) =>
      isRecord(t) &&
      typeof t.id === 'string' &&
      t.id.trim().length > 0 &&
      typeof t.title === 'string' &&
      typeof t.amount === 'number' &&
      Number.isFinite(t.amount) &&
      t.amount > 0 &&
      (t.type === 'income' || t.type === 'expense') &&
      typeof t.date === 'string' &&
      YMD_RE.test(t.date),
    (t) => {
      const category =
        typeof t.category === 'string' && t.category.trim().length > 0
          ? t.category
          : ((repaired = true), 'Other');
      const paymentMethod =
        typeof t.paymentMethod === 'string' && t.paymentMethod.trim().length > 0
          ? t.paymentMethod
          : ((repaired = true), 'Other');
      const createdAt =
        typeof t.createdAt === 'number' && Number.isFinite(t.createdAt)
          ? t.createdAt
          : ((repaired = true), Date.now());
      return {
        ...t,
        category,
        paymentMethod,
        createdAt,
        updatedAt: typeof t.updatedAt === 'number' && Number.isFinite(t.updatedAt) ? t.updatedAt : 0,
      };
    }
  );

  const exams = cleanArray<ExamReminder>(
    src.exams,
    (e) => isRecord(e) && typeof e.id === 'string',
    (e) => ({
      ...e,
      topics: Array.isArray(e.topics) ? e.topics : (repaired = true, []),
      updatedAt: typeof e.updatedAt === 'number' ? e.updatedAt : 0,
    })
  );

  const isValidYmd = (val: unknown): val is string => {
    if (typeof val !== 'string' || !YMD_RE.test(val)) return false;
    const [y, m, d] = val.split('-').map(Number);
    const dt = new Date(Date.UTC(y, m - 1, d));
    return dt.getUTCFullYear() === y && dt.getUTCMonth() === m - 1 && dt.getUTCDate() === d;
  };

  const habits = cleanArray<Habit>(
    src.habits,
    (h) => isRecord(h) && !Array.isArray(h) && typeof h.id === 'string' && h.id.trim().length > 0,
    (h) => {
      const name =
        typeof h.name === 'string' && h.name.trim().length > 0
          ? h.name
          : ((repaired = true), 'Habit');

      const targetDaysPerWeek =
        typeof h.targetDaysPerWeek === 'number' &&
        Number.isInteger(h.targetDaysPerWeek) &&
        h.targetDaysPerWeek >= 1 &&
        h.targetDaysPerWeek <= 7
          ? h.targetDaysPerWeek
          : ((repaired = true), 7);

      let completedDates: string[];
      if (!Array.isArray(h.completedDates)) {
        repaired = true;
        completedDates = [];
      } else {
        completedDates = h.completedDates.filter((d: unknown): d is string => isValidYmd(d));
        if (completedDates.length !== h.completedDates.length) {
          repaired = true;
        }
      }

      const createdAt =
        typeof h.createdAt === 'number' && Number.isFinite(h.createdAt)
          ? h.createdAt
          : ((repaired = true), Date.now());

      const streak =
        typeof h.streak === 'number' && Number.isFinite(h.streak) && h.streak >= 0
          ? h.streak
          : ((repaired = true), 0);

      const bestStreak =
        typeof h.bestStreak === 'number' && Number.isFinite(h.bestStreak) && h.bestStreak >= 0
          ? h.bestStreak
          : ((repaired = true), 0);

      const cleaned: Habit = {
        ...h,
        name,
        targetDaysPerWeek,
        completedDates,
        streak,
        bestStreak,
        createdAt,
        updatedAt:
          typeof h.updatedAt === 'number' && Number.isFinite(h.updatedAt) ? h.updatedAt : 0,
      };

      if (h.category !== undefined) {
        if (typeof h.category === 'string') {
          cleaned.category = h.category;
        } else {
          delete cleaned.category;
          repaired = true;
        }
      }

      if (h.customDays !== undefined) {
        if (!Array.isArray(h.customDays)) {
          cleaned.customDays = [];
          repaired = true;
        } else {
          const validDays = h.customDays.filter(
            (d: unknown): d is number => typeof d === 'number' && Number.isInteger(d) && d >= 0 && d <= 6
          );
          if (validDays.length !== h.customDays.length) {
            repaired = true;
          }
          cleaned.customDays = validDays;
        }
      }

      if (h.vacationPeriods !== undefined) {
        if (!Array.isArray(h.vacationPeriods)) {
          cleaned.vacationPeriods = [];
          repaired = true;
        } else {
          const validVacations: VacationPeriod[] = [];
          for (const v of h.vacationPeriods) {
            if (
              isRecord(v) &&
              !Array.isArray(v) &&
              typeof v.id === 'string' &&
              v.id.trim().length > 0 &&
              isValidYmd(v.startDate) &&
              isValidYmd(v.endDate) &&
              v.startDate <= v.endDate
            ) {
              const vp: VacationPeriod = {
                id: v.id,
                startDate: v.startDate,
                endDate: v.endDate,
              };
              if (v.reason !== undefined) {
                if (typeof v.reason === 'string') {
                  vp.reason = v.reason;
                } else {
                  repaired = true;
                }
              }
              validVacations.push(vp);
            } else {
              repaired = true;
            }
          }
          cleaned.vacationPeriods = validVacations;
        }
      }

      if (h.scheduleType !== undefined) {
        if (
          h.scheduleType === 'daily' ||
          h.scheduleType === 'weekly_target' ||
          h.scheduleType === 'custom_days'
        ) {
          cleaned.scheduleType = h.scheduleType;
        } else {
          delete cleaned.scheduleType;
          repaired = true;
        }
      }

      if (h.notes !== undefined) {
        if (!isRecord(h.notes) || Array.isArray(h.notes)) {
          delete cleaned.notes;
          repaired = true;
        } else {
          const cleanNotes: Record<string, string> = {};
          for (const [dateKey, noteVal] of Object.entries(h.notes)) {
            if (isValidYmd(dateKey) && typeof noteVal === 'string') {
              if (noteVal.length > 280) {
                cleanNotes[dateKey] = noteVal.slice(0, 280);
                repaired = true;
              } else {
                cleanNotes[dateKey] = noteVal;
              }
            } else {
              repaired = true;
            }
          }
          cleaned.notes = cleanNotes;
        }
      }

      if (h.reminderTime !== undefined) {
        if (
          typeof h.reminderTime === 'string' &&
          /^(?:[01]\d|2[0-3]):[0-5]\d$/.test(h.reminderTime)
        ) {
          cleaned.reminderTime = h.reminderTime;
        } else {
          delete cleaned.reminderTime;
          repaired = true;
        }
      }

      return cleaned;
    }
  );

  const notes = cleanArray<QuickNote>(
    src.notes,
    (n) =>
      isRecord(n) &&
      !Array.isArray(n) &&
      typeof n.id === 'string' &&
      n.id.trim().length > 0,
    (n) => {
      const content =
        typeof n.content === 'string'
          ? n.content
          : ((repaired = true), '');

      const title =
        typeof n.title === 'string' && n.title.trim().length > 0
          ? n.title
          : ((repaired = true), content.trim().slice(0, 40) || 'Untitled');

      const pinned =
        typeof n.pinned === 'boolean'
          ? n.pinned
          : ((repaired = true), false);

      const updatedAt =
        typeof n.updatedAt === 'number' && Number.isFinite(n.updatedAt)
          ? n.updatedAt
          : ((repaired = true), 0);

      const cleaned: QuickNote = {
        ...n,
        id: n.id,
        title,
        content,
        pinned,
        updatedAt,
      };

      if (n.category !== undefined) {
        if (typeof n.category === 'string') {
          cleaned.category = n.category;
        } else {
          delete cleaned.category;
          repaired = true;
        }
      }

      if (n.createdAt !== undefined) {
        if (typeof n.createdAt === 'number' && Number.isFinite(n.createdAt)) {
          cleaned.createdAt = n.createdAt;
        } else {
          delete cleaned.createdAt;
          repaired = true;
        }
      }

      if (n.contentUpdatedAt !== undefined) {
        if (typeof n.contentUpdatedAt === 'number' && Number.isFinite(n.contentUpdatedAt)) {
          cleaned.contentUpdatedAt = n.contentUpdatedAt;
        } else {
          delete cleaned.contentUpdatedAt;
          repaired = true;
        }
      }

      if (n.archived !== undefined) {
        if (typeof n.archived === 'boolean') {
          cleaned.archived = n.archived;
        } else {
          delete cleaned.archived;
          repaired = true;
        }
      }

      if (n.deletedAt !== undefined) {
        if (typeof n.deletedAt === 'number' && Number.isFinite(n.deletedAt)) {
          cleaned.deletedAt = n.deletedAt;
        } else {
          delete cleaned.deletedAt;
          repaired = true;
        }
      }

      return cleaned;
    }
  );

  const dailyMetrics =
    src.dailyMetrics === undefined
      ? []
      : cleanArray<DailyLifeMetric>(
          src.dailyMetrics,
          (m) => isRecord(m) && typeof m.date === 'string',
          (m) => ({
            ...m,
            id: typeof m.id === 'string' && m.id ? m.id : m.date,
            updatedAt: typeof m.updatedAt === 'number' ? m.updatedAt : 0,
          })
        );

  const isValidBudgetNum = (val: unknown): val is number =>
    typeof val === 'number' && Number.isFinite(val) && val >= 0;

  let budget: BudgetSettings;
  if (isRecord(src.budget) && !Array.isArray(src.budget)) {
    const monthlyBudget = isValidBudgetNum(src.budget.monthlyBudget)
      ? src.budget.monthlyBudget
      : ((repaired = true), 0);
    const savingsGoal = isValidBudgetNum(src.budget.savingsGoal)
      ? src.budget.savingsGoal
      : ((repaired = true), 0);
    budget = { monthlyBudget, savingsGoal };

    if (src.budget.categoryBudgets !== undefined) {
      if (isRecord(src.budget.categoryBudgets) && !Array.isArray(src.budget.categoryBudgets)) {
        const cleanCategoryBudgets: Record<string, number> = {};
        for (const [cat, limit] of Object.entries(src.budget.categoryBudgets)) {
          if (isValidBudgetNum(limit)) {
            cleanCategoryBudgets[cat] = limit;
          } else {
            repaired = true;
          }
        }
        budget.categoryBudgets = cleanCategoryBudgets;
      } else {
        repaired = true;
      }
    }

    if (src.budget.rollover !== undefined) {
      if (typeof src.budget.rollover === 'boolean') {
        budget.rollover = src.budget.rollover;
      } else {
        repaired = true;
      }
    }
  } else {
    repaired = true;
    budget = { monthlyBudget: 0, savingsGoal: 0 };
  }

  let recurringTransactions: RecurringTransaction[] | undefined;
  if (src.recurringTransactions !== undefined) {
    recurringTransactions = cleanArray<RecurringTransaction>(
      src.recurringTransactions,
      (r) =>
        isRecord(r) &&
        typeof r.id === 'string' &&
        r.id.trim().length > 0 &&
        typeof r.title === 'string' &&
        typeof r.amount === 'number' &&
        Number.isFinite(r.amount) &&
        r.amount > 0 &&
        (r.type === 'income' || r.type === 'expense') &&
        (r.frequency === 'weekly' || r.frequency === 'monthly') &&
        typeof r.startDate === 'string' &&
        YMD_RE.test(r.startDate),
      (r) => {
        const category =
          typeof r.category === 'string' && r.category.trim().length > 0
            ? r.category
            : ((repaired = true), 'Other');
        const paymentMethod =
          typeof r.paymentMethod === 'string' && r.paymentMethod.trim().length > 0
            ? r.paymentMethod
            : ((repaired = true), 'Other');

        const cleaned: RecurringTransaction = {
          id: r.id,
          title: r.title,
          amount: r.amount,
          type: r.type,
          category,
          paymentMethod,
          frequency: r.frequency,
          startDate: r.startDate,
          updatedAt:
            typeof r.updatedAt === 'number' && Number.isFinite(r.updatedAt) ? r.updatedAt : 0,
        };

        if (r.dayOfMonth !== undefined) {
          if (
            typeof r.dayOfMonth === 'number' &&
            Number.isInteger(r.dayOfMonth) &&
            r.dayOfMonth >= 1 &&
            r.dayOfMonth <= 31
          ) {
            cleaned.dayOfMonth = r.dayOfMonth;
          } else {
            repaired = true;
          }
        }

        if (r.endDate !== undefined) {
          if (typeof r.endDate === 'string' && YMD_RE.test(r.endDate)) {
            cleaned.endDate = r.endDate;
          } else {
            repaired = true;
          }
        }

        if (r.lastGeneratedOn !== undefined) {
          if (typeof r.lastGeneratedOn === 'string' && YMD_RE.test(r.lastGeneratedOn)) {
            cleaned.lastGeneratedOn = r.lastGeneratedOn;
          } else {
            repaired = true;
          }
        }

        if (r.createdAt !== undefined) {
          if (typeof r.createdAt === 'number' && Number.isFinite(r.createdAt)) {
            cleaned.createdAt = r.createdAt;
          } else {
            repaired = true;
          }
        }

        if (r.deletedAt !== undefined) {
          if (typeof r.deletedAt === 'number' && Number.isFinite(r.deletedAt) && r.deletedAt > 0) {
            cleaned.deletedAt = r.deletedAt;
          } else {
            repaired = true;
          }
        }

        return cleaned;
      }
    );
  }

  const data: UserAppData = {
    ...src,
    tasks,
    transactions,
    ...(recurringTransactions !== undefined ? { recurringTransactions } : {}),
    exams,
    habits,
    notes,
    dailyMetrics,
    budget,
    vtuProfile: isRecord(src.vtuProfile) ? (src.vtuProfile as UserAppData['vtuProfile']) : INITIAL_VTU_PROFILE,
    version: typeof src.version === 'number' ? src.version : 1,
    lastUpdated: typeof src.lastUpdated === 'number' ? src.lastUpdated : 0,
  };
  return { data, repaired };
}

export const CORRUPT_BACKUP_KEY = 'lifetrack_app_data_v1_corrupt_backup';

export function loadLocalData(): UserAppData {
  try {
    const raw = localStorage.getItem(LOCAL_STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (parsed && typeof parsed === 'object') {
        const { data, repaired } = sanitizeUserAppData(parsed);
        if (repaired) {
          console.error('[Data Integrity] Persisted app data was malformed and has been repaired. Original saved to', CORRUPT_BACKUP_KEY);
          try {
            localStorage.setItem(CORRUPT_BACKUP_KEY, raw);
          } catch {
            // quarantine is best-effort
          }
        }
        return data;
      }
    }
  } catch (e) {
    console.warn('Failed to read from localStorage:', e);
  }
  return EMPTY_USER_DATA;
}

export function saveLocalData(data: UserAppData): boolean {
  try {
    localStorage.setItem(LOCAL_STORAGE_KEY, JSON.stringify(data));
    return true;
  } catch (e) {
    console.error('[Persistence] Failed to save to localStorage (quota exceeded?):', e);
    try {
      window.dispatchEvent(new CustomEvent('lifetrack-storage-full'));
    } catch {
      // non-browser context
    }
    return false;
  }
}

export async function loginWithGoogle(): Promise<User | null> {
  try {
    const res = await signInWithPopup(auth, googleProvider);
    return res.user;
  } catch (err: any) {
    if (err?.code === 'auth/popup-closed-by-user' || err?.code === 'auth/cancelled-popup-request') {
      console.info('Google sign-in popup was dismissed by the user.');
      return null;
    }
    throw err;
  }
}

export async function logoutUser(): Promise<void> {
  await signOut(auth);
}

export function createGoogleUserProfile(email = 'local@device.invalid', displayName?: string): User {
  const name = displayName || 'Local User';
  const safeId = email.replace(/[^a-zA-Z0-9]/g, '_');
  return {
    uid: `local_${safeId}`,
    displayName: name,
    email,
    emailVerified: false,
    isAnonymous: true,
    photoURL: null,
    providerData: [
      {
        providerId: 'local',
        uid: email,
        displayName: name,
        email,
        phoneNumber: null,
        photoURL: null,
      },
    ],
    metadata: {},
    phoneNumber: null,
    providerId: 'local',
    tenantId: null,
    delete: async () => {},
    getIdToken: async () => '',
    getIdTokenResult: async () => ({} as any),
    reload: async () => {},
    toJSON: () => ({
      uid: `local_${safeId}`,
      displayName: name,
      email,
      emailVerified: false,
      isAnonymous: true,
    }),
  } as unknown as User;
}

function hasMergedChanges(cloudData: UserAppData, merged: UserAppData): boolean {
  const serialize = (d: UserAppData) =>
    JSON.stringify({
      tasks: d.tasks,
      transactions: d.transactions,
      recurringTransactions: d.recurringTransactions || [],
      exams: d.exams,
      habits: d.habits,
      notes: d.notes,
      dailyMetrics: d.dailyMetrics || [],
      budget: d.budget,
      vtuProfile: d.vtuProfile,
      masterPlan: d.masterPlan,
    });
  return serialize(cloudData) !== serialize(merged);
}

export function subscribeToUserDoc(
  userId: string,
  onUpdate: (data: UserAppData) => void,
  onError: (err: unknown) => void
) {
  if (!auth.currentUser) {
    const local = loadLocalData();
    onUpdate(local);
    return () => {};
  }

  const userRef = doc(db, 'users', userId);
  return onSnapshot(
    userRef,
    (snapshot) => {
      if (snapshot.exists()) {
        const { data: sanitizedCloudData } = sanitizeUserAppData(snapshot.data());
        const localData = loadLocalData();
        const merged = mergeUserAppData(sanitizedCloudData, localData);
        saveLocalData(merged);
        onUpdate(merged);

        if (hasMergedChanges(sanitizedCloudData, merged)) {
          const pushDoc = stripUndefined<UserAppData>({
            ...merged,
            version: (sanitizedCloudData.version || 1) + 1,
            lastUpdated: Date.now(),
          });
          setDoc(userRef, pushDoc, { merge: true }).catch((err) => {
            console.warn('Reconcile cloud merge notice:', err?.message || err);
          });
        }
      } else {
        const localData = loadLocalData();
        const shouldMigrate = hasUserCreatedContent(localData);
        const initialToSave = shouldMigrate ? localData : EMPTY_USER_DATA;
        const initialDoc = stripUndefined<UserAppData>({
          ...initialToSave,
          version: 1,
          lastUpdated: Date.now(),
        });
        setDoc(userRef, initialDoc).catch((err) => {
          console.warn('Initial cloud seed notice:', err?.message || err);
        });
        saveLocalData(initialDoc);
        onUpdate(initialDoc);
      }
    },
    (err) => {
      console.warn('Firestore subscription notice:', err?.message || err);
      onError(err);
    }
  );
}

export async function saveUserDataToCloud(userId: string, data: UserAppData): Promise<void> {
  const nextVersion = (data.version || 1) + 1;
  const dataToSave = stripUndefined<UserAppData>({
    ...data,
    version: nextVersion,
    lastUpdated: Date.now(),
  });
  saveLocalData(dataToSave);

  if (!auth.currentUser) {
    throw new Error('Not signed into Firebase Authentication. Cloud sync requires an active cloud session.');
  }

  if (auth.currentUser.uid !== userId) {
    throw new Error('Active session does not match document owner.');
  }

  const userRef = doc(db, 'users', userId);
  await setDoc(userRef, dataToSave, { merge: true });
}

const DELETABLE_USER_SUBCOLLECTIONS = ['habits', 'metrics', 'syncState'] as const;

export interface DeleteCloudUserDataDeps {
  getAuthUser?: () => User | null;
  getDocs?: typeof getDocs;
  deleteDoc?: typeof deleteDoc;
  deleteAuthUser?: (user: User) => Promise<void>;
  getCollectionRef?: (uid: string, subcollection: string) => any;
  getUserDocRef?: (uid: string) => any;
}

/**
 * Deletes the user's deletable Firestore documents (habits, metrics, syncState subcollections,
 * then the canonical users/{uid} document) followed by the Firebase Auth user.
 * Note: users/{uid}/deltas is append-only (allow delete: if false in firestore.rules).
 */
export async function deleteCloudUserData(
  uid: string,
  deps?: DeleteCloudUserDataDeps
): Promise<void> {
  const currentAuthUser = deps?.getAuthUser ? deps.getAuthUser() : auth.currentUser;
  if (!currentAuthUser || currentAuthUser.uid !== uid) {
    throw new Error('You must be signed in as this account owner to delete cloud data.');
  }

  const getDocsFn = deps?.getDocs ?? getDocs;
  const deleteDocFn = deps?.deleteDoc ?? deleteDoc;
  const deleteAuthUserFn = deps?.deleteAuthUser ?? deleteUser;
  const getCollectionRefFn =
    deps?.getCollectionRef ?? ((userId: string, sub: string) => collection(db, 'users', userId, sub));
  const getUserDocRefFn = deps?.getUserDocRef ?? ((userId: string) => doc(db, 'users', userId));

  for (const subcollection of DELETABLE_USER_SUBCOLLECTIONS) {
    const colRef = getCollectionRefFn(uid, subcollection);
    const snap = await getDocsFn(colRef);
    for (const docSnap of snap.docs) {
      await deleteDocFn(docSnap.ref);
    }
  }

  await deleteDocFn(getUserDocRefFn(uid));

  try {
    await deleteAuthUserFn(currentAuthUser);
  } catch (err: any) {
    if (err?.code === 'auth/requires-recent-login') {
      const reauthErr = new Error(
        'For your security, please sign in again and retry deleting your account.'
      ) as Error & { code?: string };
      reauthErr.code = 'auth/requires-recent-login';
      throw reauthErr;
    }
    throw err;
  }
}

