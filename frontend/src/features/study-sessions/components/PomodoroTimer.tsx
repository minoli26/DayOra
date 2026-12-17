import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Bell, Pause, Play, RotateCcw, SkipForward, Square } from 'lucide-react';
import { Button, Card, Select } from '@/components/ui';
import { cn } from '@/lib/cn';
import { studyApi, studyKeys } from '@/features/study/api';
import { alarm, DURATIONS, focusMinutes, mmss, PHASE_LABEL, remainingMs, usePomodoro } from '../pomodoro';
import { LogModal } from './LogModal';

/** 25 / 5 Pomodoro timer with a long break after every 4th block; finishing saves a study log (E11-02). */
export function PomodoroTimer() {
  const p = usePomodoro();
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules() });
  const [now, setNow] = useState(() => Date.now());
  const [logging, setLogging] = useState(false);
  const running = Boolean(p.endsAt);
  const left = remainingMs(p, now);
  const moduleId = p.moduleId || modules.data?.[0]?.id || '';

  useEffect(() => {
    if (!running) return;
    const t = window.setInterval(() => setNow(Date.now()), 500);
    return () => window.clearInterval(t);
  }, [running]);

  useEffect(() => {
    if (running && left === 0) {
      const wasFocus = p.phase === 'focus';
      p.advance(Date.now(), false);
      alarm(wasFocus ? 'Focus block done' : 'Break over', wasFocus ? 'Time for a break.' : 'Ready for the next focus block?');
    }
  }, [running, left, p]);

  const total = DURATIONS[p.phase];
  const pct = Math.min(100, ((total - left) / total) * 100);
  const focused = focusMinutes(p, now);
  const canNotify = typeof Notification !== 'undefined' && Notification.permission === 'default';

  return (
    <Card className="mx-auto max-w-md text-center">
      <Select label="Studying" value={moduleId} onChange={(e) => p.setTarget(e.target.value)} disabled={running}>
        {(modules.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
      </Select>
      <div className="relative mx-auto my-6 h-56 w-56">
        <svg viewBox="0 0 100 100" className="h-full w-full -rotate-90" aria-hidden>
          <circle cx="50" cy="50" r="45" className="fill-none stroke-surface-2" strokeWidth="6" />
          <circle cx="50" cy="50" r="45" className={cn('fill-none transition-all', p.phase === 'focus' ? 'stroke-brand' : 'stroke-success')}
                  strokeWidth="6" strokeLinecap="round" strokeDasharray={`${(pct / 100) * 282.7} 282.7`} />
        </svg>
        <div className="absolute inset-0 flex flex-col items-center justify-center">
          <p className="text-sm font-semibold text-muted">{PHASE_LABEL[p.phase]}</p>
          <p className="text-5xl font-bold tabular-nums" role="timer" aria-live="off">{mmss(left)}</p>
          <p className="mt-1 text-xs text-muted">{p.completed} pomodoro{p.completed === 1 ? '' : 's'} - {focused} min focused</p>
        </div>
      </div>
      <div className="flex flex-wrap justify-center gap-2">
        {running ? <Button icon={<Pause className="h-4 w-4" />} onClick={() => p.pause()}>Pause</Button>
          : <Button icon={<Play className="h-4 w-4" />} disabled={!moduleId} onClick={() => { if (!p.moduleId) p.setTarget(moduleId); p.start(); }}>{p.startedAt ? 'Resume' : 'Start'}</Button>}
        <Button variant="secondary" icon={<SkipForward className="h-4 w-4" />} onClick={() => p.advance(Date.now(), running)}>Skip</Button>
        <Button variant="secondary" icon={<Square className="h-4 w-4" />} disabled={focused < 1} onClick={() => { p.pause(); setLogging(true); }}>Finish & log</Button>
        <Button variant="ghost" icon={<RotateCcw className="h-4 w-4" />} onClick={() => p.reset()}>Reset</Button>
      </div>
      {canNotify && (
        <button type="button" className="mt-4 inline-flex items-center gap-1 text-xs text-brand" onClick={() => Notification.requestPermission()}>
          <Bell className="h-3 w-3" /> Notify me when a block ends
        </button>
      )}
      <LogModal open={logging} onClose={() => setLogging(false)} onSaved={() => p.reset()}
                draft={{ moduleId, sessionId: p.sessionId, startedAt: p.startedAt ?? undefined, durationMinutes: Math.max(1, focused), pomodoros: p.completed, source: 'TIMER' }} />
    </Card>
  );
}
