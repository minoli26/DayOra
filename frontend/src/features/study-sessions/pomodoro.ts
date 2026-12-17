import { create } from 'zustand';
import { persist } from 'zustand/middleware';

export type Phase = 'focus' | 'short' | 'long';

export const DURATIONS: Record<Phase, number> = { focus: 25 * 60_000, short: 5 * 60_000, long: 15 * 60_000 };
export const PHASE_LABEL: Record<Phase, string> = { focus: 'Focus', short: 'Short break', long: 'Long break' };

/** After a focus block comes a break (every 4th is long); after a break comes focus. */
export function nextPhase(phase: Phase, completedFocus: number): Phase {
  if (phase !== 'focus') return 'focus';
  return completedFocus > 0 && completedFocus % 4 === 0 ? 'long' : 'short';
}

interface PomodoroState {
  phase: Phase;
  /** Epoch ms when the running phase ends; null when paused or idle. */
  endsAt: number | null;
  /** Remaining ms while paused. */
  remaining: number;
  completed: number;
  focusMs: number;
  startedAt: string | null;
  moduleId: string;
  sessionId: string | null;
  setTarget: (moduleId: string, sessionId?: string | null) => void;
  start: (now?: number) => void;
  pause: (now?: number) => void;
  /** Moves to the next phase (when the time is up, or when the user skips). */
  advance: (now?: number, autoStart?: boolean) => void;
  reset: () => void;
}

const initial = { phase: 'focus' as Phase, endsAt: null, remaining: DURATIONS.focus, completed: 0, focusMs: 0, startedAt: null, sessionId: null };

/**
 * Pomodoro timer state (E11-02). It stores timestamps rather than counting ticks, so the timer stays correct
 * when the tab sleeps or the page reloads (persisted in localStorage).
 */
export const usePomodoro = create<PomodoroState>()(
  persist(
    (set, get) => ({
      ...initial,
      moduleId: '',
      setTarget: (moduleId, sessionId = null) => set({ moduleId, sessionId }),
      start: (now = Date.now()) => {
        const s = get();
        if (s.endsAt) return;
        set({ endsAt: now + s.remaining, startedAt: s.startedAt ?? new Date(now).toISOString() });
      },
      pause: (now = Date.now()) => {
        const s = get();
        if (!s.endsAt) return;
        const remaining = Math.max(0, s.endsAt - now);
        set({ endsAt: null, remaining, focusMs: s.phase === 'focus' ? s.focusMs + (s.remaining - remaining) : s.focusMs });
      },
      advance: (now = Date.now(), autoStart = false) => {
        const s = get();
        const left = s.endsAt ? Math.max(0, s.endsAt - now) : s.remaining;
        const focusMs = s.phase === 'focus' ? s.focusMs + (s.remaining - left) : s.focusMs;
        // A focus block counts only when it ran to the end (skipping it early does not).
        const completed = s.phase === 'focus' && left <= 1000 ? s.completed + 1 : s.completed;
        const phase = nextPhase(s.phase, completed);
        set({ phase, completed, focusMs, remaining: DURATIONS[phase], endsAt: autoStart ? now + DURATIONS[phase] : null });
      },
      reset: () => set({ ...initial }),
    }),
    { name: 'dayora-pomodoro' },
  ),
);

/** Milliseconds left in the current phase. */
export function remainingMs(s: Pick<PomodoroState, 'endsAt' | 'remaining'>, now = Date.now()): number {
  return s.endsAt ? Math.max(0, s.endsAt - now) : s.remaining;
}

/** Focus time so far including the running block, in whole minutes. */
export function focusMinutes(s: Pick<PomodoroState, 'phase' | 'endsAt' | 'remaining' | 'focusMs'>, now = Date.now()): number {
  const running = s.phase === 'focus' && s.endsAt ? s.remaining - (s.endsAt - now) : 0;
  return Math.round((s.focusMs + Math.max(0, running)) / 60_000);
}

export function mmss(ms: number): string {
  const total = Math.ceil(ms / 1000);
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

/** Short beep with the Web Audio API plus a browser notification when allowed. */
export function alarm(title: string, body: string) {
  try {
    const AudioCtx = window.AudioContext ?? (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (AudioCtx) {
      const ctx = new AudioCtx();
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.frequency.value = 880;
      gain.gain.setValueAtTime(0.25, ctx.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 1.2);
      osc.connect(gain).connect(ctx.destination);
      osc.start();
      osc.stop(ctx.currentTime + 1.2);
    }
  } catch {
    // Audio is optional.
  }
  if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
    new Notification(title, { body });
  }
}
