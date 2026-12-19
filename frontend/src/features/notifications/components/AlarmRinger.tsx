import { useEffect, useRef, useState, type ReactNode } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { AlarmClock } from 'lucide-react';
import { Button, Modal } from '@/components/ui';
import { useAuthStore } from '@/stores/authStore';
import { notificationApi, type Alarm } from '../api';
import { playSound, repeatsFor } from '../alarmSound';
import { dueAt } from '../utils';

/** Rings alarms in an open tab: sound plus a dialog with stop and snooze (E19-03). */
export function AlarmRinger({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const loggedIn = useAuthStore((s) => Boolean(s.accessToken));
  const { data: alarms } = useQuery({
    queryKey: ['alarms'], queryFn: notificationApi.alarms, enabled: loggedIn, refetchInterval: 60_000,
    refetchIntervalInBackground: true,
  });
  const [ringing, setRinging] = useState<Alarm | null>(null);
  const rung = useRef(new Set<string>());

  useEffect(() => {
    if (!loggedIn || !alarms?.length) return undefined;
    const tick = () => {
      for (const a of alarms) {
        const at = dueAt(a, Date.now());
        if (at && !rung.current.has(`${a.id}@${at}`)) {
          rung.current.add(`${a.id}@${at}`);
          setRinging(a);
        }
      }
    };
    tick();
    const t = window.setInterval(tick, 1000);
    return () => window.clearInterval(t);
  }, [alarms, loggedIn]);

  useEffect(() => (ringing ? playSound(ringing.sound, repeatsFor(ringing.sound, 60)) : undefined), [ringing]);

  const stop = () => {
    setRinging(null);
    void qc.invalidateQueries({ queryKey: ['alarms'] });
  };
  const snooze = async (minutes: number) => {
    const alarm = ringing!;
    setRinging(null);
    await notificationApi.snoozeAlarm(alarm.id, minutes).catch(() => undefined);
    void qc.invalidateQueries({ queryKey: ['alarms'] });
  };

  return (
    <>
      {children}
      {ringing && loggedIn && (
        <Modal open onClose={stop} size="sm" title={ringing.label}
          footer={(
            <>
              <Button variant="secondary" onClick={() => void snooze(5)}>Snooze 5 min</Button>
              <Button variant="secondary" onClick={() => void snooze(10)}>10 min</Button>
              <Button onClick={stop}>Stop</Button>
            </>
          )}>
          <p className="flex items-center gap-3 text-3xl font-semibold tabular-nums">
            <AlarmClock className="h-8 w-8 animate-pulse text-brand motion-reduce:animate-none" aria-hidden />
            {ringing.time.slice(0, 5)}
          </p>
        </Modal>
      )}
    </>
  );
}
