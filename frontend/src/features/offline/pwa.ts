import { create } from 'zustand';

/** Chrome's install event; not part of the DOM typings. */
interface InstallEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

interface PwaState {
  install: InstallEvent | null;
  installed: boolean;
  /** Loads the new version; set when one is waiting. */
  update: (() => void) | null;
}

export const usePwaStore = create<PwaState>(() => ({
  install: null,
  installed: window.matchMedia('(display-mode: standalone)').matches,
  update: null,
}));

export async function installApp(): Promise<void> {
  const event = usePwaStore.getState().install;
  if (!event) return;
  await event.prompt();
  const { outcome } = await event.userChoice;
  // the event can be used only once
  usePwaStore.setState({ install: null, installed: outcome === 'accepted' });
}

/** Registers the Workbox service worker that keeps the app shell on the device (E28-02). */
export function startPwa(): () => void {
  const onInstall = (e: Event) => {
    e.preventDefault();
    usePwaStore.setState({ install: e as InstallEvent });
  };
  const onInstalled = () => usePwaStore.setState({ install: null, installed: true });
  window.addEventListener('beforeinstallprompt', onInstall);
  window.addEventListener('appinstalled', onInstalled);
  if (import.meta.env.PROD && 'serviceWorker' in navigator) {
    void import('workbox-window').then(({ Workbox }) => {
      const wb = new Workbox('/sw.js');
      wb.addEventListener('waiting', () => {
        usePwaStore.setState({
          update: () => {
            wb.addEventListener('controlling', () => window.location.reload());
            wb.messageSkipWaiting();
          },
        });
      });
      return wb.register();
    }).catch(() => undefined); // the app works without a worker, just not offline
  }
  return () => {
    window.removeEventListener('beforeinstallprompt', onInstall);
    window.removeEventListener('appinstalled', onInstalled);
  };
}
