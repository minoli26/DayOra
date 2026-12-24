import { Component, type ReactNode } from 'react';
import { RefreshCw, TriangleAlert } from 'lucide-react';
import { Button } from './Button';

/** What the user sees instead of an empty screen when part of the app fails. */
export function Crash({ title = 'This page could not be shown', onRetry }: { title?: string; onRetry: () => void }) {
  return (
    <div role="alert" className="card mx-auto my-6 flex w-full max-w-lg flex-col items-center gap-3 p-8 text-center">
      <span className="flex h-12 w-12 items-center justify-center rounded-2xl bg-warning/10 text-warning"><TriangleAlert className="h-6 w-6" aria-hidden /></span>
      <p className="text-base font-semibold">{title}</p>
      <p className="text-sm text-muted">Nothing you saved is lost. Check your connection and try again.</p>
      <Button variant="secondary" icon={<RefreshCw className="h-4 w-4" />} onClick={onRetry}>Try again</Button>
    </div>
  );
}

interface Props {
  children: ReactNode;
  /** Shown after an error; `retry` renders the children again. */
  fallback: (retry: () => void) => ReactNode;
}

/** Keeps an error in one part of the screen from taking down everything else. */
export class ErrorBoundary extends Component<Props, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  render() {
    return this.state.failed ? this.props.fallback(() => this.setState({ failed: false })) : this.props.children;
  }
}

/** For cards on a page with many of them: only the broken card is replaced. */
export function CardBoundary({ children }: { children: ReactNode }) {
  return (
    <ErrorBoundary fallback={(retry) => (
      <div role="alert" className="card flex h-full flex-col items-start justify-center gap-2 p-5 text-sm">
        <p className="font-semibold">This card could not be shown</p>
        <Button size="sm" variant="secondary" onClick={retry}>Try again</Button>
      </div>
    )}>
      {children}
    </ErrorBoundary>
  );
}
