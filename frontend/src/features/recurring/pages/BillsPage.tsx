import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import FullCalendar from '@fullcalendar/react';
import dayGridPlugin from '@fullcalendar/daygrid';
import interactionPlugin from '@fullcalendar/interaction';
import type { DatesSetArg, EventClickArg } from '@fullcalendar/core';
import { CalendarClock, Pencil, Plus, Trash2 } from 'lucide-react';
import { Badge, Button, Card, CardHeader, CategoryIcon, ConfirmDialog, EmptyState, ErrorBanner, PageHeader, Spinner, Tabs } from '@/components/ui';
import { formatDate, formatLKR, isoDate } from '@/lib/format';
import { cn } from '@/lib/cn';
import { recurringApi, type Bill, type RecurringItem } from '../api';
import { dueLabel, scheduleLabel, statusTone } from '../utils';
import { RecurringForm } from '../components/RecurringForm';
import { SettleModal } from '../components/SettleModal';
import { BillsSmartEntry } from '../components/BillsSmartEntry';

type Tab = 'upcoming' | 'calendar' | 'recurring';

/** E04-01 .. E04-05: recurring payments & income, generated bills, upcoming list and calendar. */
export function BillsPage() {
  const [params] = useSearchParams();
  const highlight = params.get('bill');
  const [tab, setTab] = useState<Tab>('upcoming');
  const [form, setForm] = useState<{ open: boolean; item?: RecurringItem | null; direction?: 'EXPENSE' | 'INCOME' }>({ open: false });
  const [settling, setSettling] = useState<Bill | null>(null);

  return (
    <div>
      <PageHeader title="Bills & recurring" description="Rent, phone and internet packages, subscriptions and your regular income. Add them once - every month after that they show up here by themselves."
                  actions={<>
                    <Button icon={<Plus className="h-4 w-4" />} onClick={() => setForm({ open: true, direction: 'INCOME' })}>Add income</Button>
                    <Button icon={<Plus className="h-4 w-4" />} onClick={() => setForm({ open: true, direction: 'EXPENSE' })}>Add payment</Button>
                    <BillsSmartEntry />
                  </>} />
      <Tabs<Tab> value={tab} onChange={setTab}
                 tabs={[{ value: 'upcoming', label: 'Upcoming' }, { value: 'calendar', label: 'Calendar' }, { value: 'recurring', label: 'All recurring' }]} />
      {tab === 'upcoming' && <UpcomingTab highlight={highlight} onSettle={setSettling} onAdd={() => setForm({ open: true, direction: 'EXPENSE' })} />}
      {tab === 'calendar' && <CalendarTab onSettle={setSettling} />}
      {tab === 'recurring' && <RecurringTab onEdit={(item) => setForm({ open: true, item })} />}
      <RecurringForm open={form.open} item={form.item} direction={form.direction} onClose={() => setForm({ open: false })} />
      <SettleModal bill={settling} onClose={() => setSettling(null)} />
    </div>
  );
}

function BillRow({ bill, onSettle, highlight }: { bill: Bill; onSettle: (b: Bill) => void; highlight?: boolean }) {
  const income = bill.direction === 'INCOME';
  return (
    <div className={cn('flex items-center gap-3 px-4 py-3', highlight && 'bg-brand/5 ring-1 ring-inset ring-brand/40')}>
      <CategoryIcon name={bill.categoryIcon} color={bill.categoryColor} />
      <div className="min-w-0 flex-1">
        <p className="truncate text-sm font-medium">{bill.name}</p>
        <p className={cn('text-xs', bill.overdue ? 'font-medium text-danger' : 'text-muted')}>
          {formatDate(bill.dueDate, { weekday: 'short', day: 'numeric', month: 'short' })} - {dueLabel(bill)}
        </p>
      </div>
      <div className="text-right">
        <p className={cn('text-sm font-semibold', income && 'text-success')}>
          {income ? '+' : ''}{formatLKR(bill.amount)}{bill.amountType === 'ESTIMATED' && <span className="text-xs font-normal text-muted"> est.</span>}
        </p>
        <Badge tone={statusTone(bill.displayStatus)}>{bill.displayStatus.toLowerCase()}</Badge>
      </div>
      <Button size="sm" variant={bill.overdue ? 'danger' : 'secondary'} onClick={() => onSettle(bill)}>
        {income ? 'Received' : 'Pay'}
      </Button>
    </div>
  );
}

function UpcomingTab({ highlight, onSettle, onAdd }: { highlight: string | null; onSettle: (b: Bill) => void; onAdd: () => void }) {
  const { data, isLoading, error } = useQuery({ queryKey: ['bills', 'upcoming', 30], queryFn: () => recurringApi.upcoming(30) });
  const { data: next } = useQuery({ queryKey: ['recurring', 'next-income'], queryFn: recurringApi.nextIncome });
  if (isLoading) return <Spinner />;
  if (error) return <ErrorBanner error={error} />;
  if (!data) return null;
  const empty = data.overdue.length === 0 && data.upcoming.length === 0;

  return (
    <div className="flex flex-col gap-4">
      <div className="grid gap-4 sm:grid-cols-3">
        <Card><p className="text-sm text-muted">To pay in the next 30 days</p><p className="text-2xl font-semibold">{formatLKR(data.totalToPay, { whole: true })}</p></Card>
        <Card><p className="text-sm text-muted">Expected income</p><p className="text-2xl font-semibold text-success">{formatLKR(data.totalExpectedIncome, { whole: true })}</p></Card>
        <Card>
          <p className="text-sm text-muted">Next income</p>
          <p className="text-2xl font-semibold">{next?.date ? formatDate(next.date, { day: 'numeric', month: 'short' }) : 'Not set'}</p>
          <p className="text-xs text-muted">{next?.source === 'PROFILE_PAYDAY' ? 'From your payday setting' : next?.name ?? 'Add a recurring income'}</p>
        </Card>
      </div>
      {empty ? (
        <EmptyState icon={<CalendarClock className="h-8 w-8" />} title="Nothing due soon"
                    description="Add your boarding fee, utilities and subscriptions - DayOra reminds you 3 days and 1 day before."
                    action={<Button onClick={onAdd}>Add recurring payment</Button>} />
      ) : (
        <>
          {data.overdue.length > 0 && (
            <Card className="border-danger/40 p-0 sm:p-0">
              <div className="border-b border-border px-4 py-3 text-sm font-semibold text-danger">Overdue</div>
              <div className="divide-y divide-border">
                {data.overdue.map((b) => <BillRow key={b.id} bill={b} onSettle={onSettle} highlight={b.id === highlight} />)}
              </div>
            </Card>
          )}
          <Card className="p-0 sm:p-0">
            <div className="border-b border-border px-4 py-3 text-sm font-semibold">Next 30 days</div>
            <div className="divide-y divide-border">
              {data.upcoming.map((b) => <BillRow key={b.id} bill={b} onSettle={onSettle} highlight={b.id === highlight} />)}
            </div>
          </Card>
        </>
      )}
    </div>
  );
}

function CalendarTab({ onSettle }: { onSettle: (b: Bill) => void }) {
  const [range, setRange] = useState<{ from: string; to: string } | null>(null);
  const { data: events = [] } = useQuery({
    queryKey: ['bills', 'calendar', range],
    queryFn: () => recurringApi.calendar(range!.from, range!.to),
    enabled: Boolean(range),
  });
  const { data: upcoming } = useQuery({ queryKey: ['bills', 'upcoming', 30], queryFn: () => recurringApi.upcoming(30) });

  const onDates = (arg: DatesSetArg) => {
    const end = new Date(arg.end);
    end.setDate(end.getDate() - 1);
    setRange({ from: isoDate(arg.start), to: isoDate(end) });
  };
  const onClick = (arg: EventClickArg) => {
    const bill = [...(upcoming?.overdue ?? []), ...(upcoming?.upcoming ?? [])].find((b) => b.id === arg.event.id);
    if (bill) onSettle(bill);
  };

  return (
    <Card>
      <CardHeader title="Payments calendar" subtitle="Bills in amber, overdue in red, income in green. Click a pending bill to pay it." />
      <FullCalendar
        plugins={[dayGridPlugin, interactionPlugin]}
        initialView="dayGridMonth"
        height="auto"
        firstDay={1}
        headerToolbar={{ left: 'prev,next today', center: 'title', right: '' }}
        events={events.map((e) => ({ id: e.id, title: e.title, start: e.start, allDay: true, color: e.color,
          classNames: e.status === 'PAID' || e.status === 'RECEIVED' ? ['opacity-50'] : [] }))}
        datesSet={onDates}
        eventClick={onClick}
      />
    </Card>
  );
}

function RecurringTab({ onEdit }: { onEdit: (item: RecurringItem) => void }) {
  const qc = useQueryClient();
  const { data: items = [], isLoading } = useQuery({ queryKey: ['recurring'], queryFn: recurringApi.list });
  const [deleting, setDeleting] = useState<RecurringItem | null>(null);
  const remove = useMutation({
    mutationFn: (id: string) => recurringApi.remove(id),
    onSuccess: () => { setDeleting(null); qc.invalidateQueries({ queryKey: ['recurring'] }); qc.invalidateQueries({ queryKey: ['bills'] }); },
  });
  if (isLoading) return <Spinner />;
  if (items.length === 0) return <EmptyState title="No recurring items yet" description="Add a payment or income that repeats." />;
  return (
    <>
      <Card className="divide-y divide-border p-0 sm:p-0">
        {items.map((i) => (
          <div key={i.id} className={cn('flex items-center gap-3 px-4 py-3', !i.active && 'opacity-60')}>
            <CategoryIcon name={i.direction === 'INCOME' ? 'wallet' : i.categoryIcon} color={i.direction === 'INCOME' ? '#16a34a' : i.categoryColor} />
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-medium">{i.name} {!i.active && <Badge>Paused</Badge>}</p>
              <p className="text-xs text-muted">
                {scheduleLabel(i)}{i.nextDueDate && ` - next ${formatDate(i.nextDueDate, { day: 'numeric', month: 'short' })}`}
                {i.endDate && ` - ends ${formatDate(i.endDate)}`}
              </p>
            </div>
            <p className={cn('text-sm font-semibold', i.direction === 'INCOME' && 'text-success')}>{formatLKR(i.amount)}</p>
            <Button variant="ghost" size="icon" aria-label={`Edit ${i.name}`} onClick={() => onEdit(i)}><Pencil className="h-4 w-4" /></Button>
            <Button variant="ghost" size="icon" aria-label={`Delete ${i.name}`} onClick={() => setDeleting(i)}><Trash2 className="h-4 w-4" /></Button>
          </div>
        ))}
      </Card>
      <ConfirmDialog open={Boolean(deleting)} title="Delete recurring item?"
                     message="Future unpaid bills are removed too. Payments you already recorded stay in your history."
                     loading={remove.isPending} onCancel={() => setDeleting(null)} onConfirm={() => deleting && remove.mutate(deleting.id)} />
    </>
  );
}
