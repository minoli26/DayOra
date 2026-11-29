import type { ReactNode } from 'react';
import { BellRing, CalendarCheck, PiggyBank, Wallet } from 'lucide-react';
import { Brand } from '@/app/AppLayout';

const HIGHLIGHTS = [
  { icon: Wallet, title: 'Every rupee, in seconds', text: 'One-tap tea, bus and lunch entries with categories made for boarding life.' },
  { icon: PiggyBank, title: 'Budgets that warn you early', text: 'Alerts at 50%, 80% and 100% so the month never ends short.' },
  { icon: BellRing, title: 'Never miss a bill', text: 'Boarding fees, utilities and subscriptions with reminders before they are due.' },
  { icon: CalendarCheck, title: 'Study and work, together', text: 'Plan your time around lectures, shifts and deadlines (coming next).' },
];

/** Split-screen layout for login, register, password reset and onboarding. */
export function AuthLayout({ title, subtitle, children, footer }: {
  title: string;
  subtitle?: ReactNode;
  children: ReactNode;
  footer?: ReactNode;
}) {
  return (
    <div className="grid min-h-screen lg:grid-cols-[1.05fr_1fr]">
      <aside className="relative hidden overflow-hidden bg-gradient-to-br from-teal-600 via-teal-700 to-indigo-800 p-12 text-white lg:flex lg:flex-col">
        <div className="pointer-events-none absolute -left-24 -top-24 h-80 w-80 rounded-full bg-white/10 blur-3xl" aria-hidden />
        <div className="pointer-events-none absolute -bottom-32 -right-16 h-96 w-96 rounded-full bg-indigo-400/20 blur-3xl" aria-hidden />
        <div className="relative flex items-center gap-2.5">
          <img src="/favicon.svg" alt="" className="h-10 w-10 rounded-xl ring-1 ring-white/30" />
          <span className="text-2xl font-extrabold tracking-tight">DayOra</span>
        </div>
        <div className="relative my-auto max-w-lg">
          <h2 className="text-4xl font-extrabold leading-tight tracking-tight">
            Manage your money.<br />Organise your time.<br />
            <span className="text-teal-200">Balance your life.</span>
          </h2>
          <ul className="mt-10 flex flex-col gap-5">
            {HIGHLIGHTS.map(({ icon: Icon, title: t, text }) => (
              <li key={t} className="flex gap-4">
                <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-white/15 ring-1 ring-white/25 backdrop-blur">
                  <Icon className="h-5 w-5" />
                </span>
                <span>
                  <span className="block font-semibold">{t}</span>
                  <span className="block text-sm text-white/75">{text}</span>
                </span>
              </li>
            ))}
          </ul>
        </div>
        <p className="relative text-xs text-white/60">Built for students and young professionals living away from home.</p>
      </aside>

      <main className="flex items-center justify-center px-4 py-10 sm:px-8">
        <div className="w-full max-w-md animate-fade-in">
          <div className="mb-8 flex justify-center lg:hidden"><Brand /></div>
          <div className="card p-6 shadow-card-hover sm:p-9">
            <h1 className="text-2xl font-bold tracking-tight">{title}</h1>
            {subtitle && <p className="mt-1.5 text-sm text-muted">{subtitle}</p>}
            <div className="mt-7">{children}</div>
          </div>
          {footer && <div className="mt-5 text-center text-sm text-muted">{footer}</div>}
        </div>
      </main>
    </div>
  );
}
