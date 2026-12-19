import { useEffect, useState } from 'react';
import { BellRing } from 'lucide-react';
import { Button, Card, CardHeader, ErrorBanner } from '@/components/ui';
import { notificationApi } from '../api';
import { disablePush, enablePush, pushState, type PushState } from '../push';

/** Explains push notifications before the browser asks for permission (E19-05). */
export function PushCard() {
  const [state, setState] = useState<PushState | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [info, setInfo] = useState('');

  useEffect(() => { void pushState().then(setState, () => setState('unsupported')); }, []);

  const run = async (action: () => Promise<PushState | void>) => {
    setBusy(true);
    setError(null);
    setInfo('');
    try {
      const next = await action();
      if (next) setState(next);
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Card>
      <CardHeader icon={<BellRing className="h-5 w-5" />} title="Push notifications on this device" subtitle="Reminders and alarms reach you even when DayOra is closed." />
      <div className="space-y-3 text-sm">
        {Boolean(error) && <ErrorBanner error={error} />}
        {state === 'unsupported' && <p className="text-muted">This browser does not support push notifications. On an iPhone, add DayOra to the Home Screen first.</p>}
        {state === 'denied' && <p className="text-muted">Notifications are blocked for DayOra. Allow them in your browser&apos;s site settings, then reload this page.</p>}
        {state === 'off' && (
          <>
            <p className="text-muted">
              Your browser will ask for permission next. DayOra only sends the types you switch on below, and stays quiet
              during your quiet hours. You can turn this off at any time.
            </p>
            <Button icon={<BellRing className="h-4 w-4" />} loading={busy} onClick={() => void run(enablePush)}>Turn on</Button>
          </>
        )}
        {state === 'on' && (
          <div className="flex flex-wrap items-center gap-2">
            <p className="mr-auto font-medium text-success">On for this device</p>
            <Button size="sm" variant="secondary" loading={busy} onClick={() => void run(async () => {
              const { sent } = await notificationApi.testPush();
              setInfo(sent ? `Test sent to ${sent} device${sent > 1 ? 's' : ''}.` : 'No device accepted the test. Turn push off and on again.');
            })}>Send a test</Button>
            <Button size="sm" variant="ghost" disabled={busy} onClick={() => void run(disablePush)}>Turn off</Button>
          </div>
        )}
        {info && <p role="status" className="text-xs text-muted">{info}</p>}
      </div>
    </Card>
  );
}
