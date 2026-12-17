import type { ReactElement, ReactNode } from 'react';
import { ResponsiveContainer } from 'recharts';
import { Card, CardHeader } from './Card';

/** Card wrapper that gives a Recharts chart a responsive box. */
export function ChartCard({ title, subtitle, action, height = 260, children, footer }: {
  title: ReactNode;
  subtitle?: ReactNode;
  action?: ReactNode;
  height?: number;
  children: ReactElement;
  footer?: ReactNode;
}) {
  return (
    <Card>
      <CardHeader title={title} subtitle={subtitle} action={action} />
      <div style={{ height }} className="w-full">
        <ResponsiveContainer width="100%" height="100%">
          {children}
        </ResponsiveContainer>
      </div>
      {footer && <div className="mt-3">{footer}</div>}
    </Card>
  );
}

