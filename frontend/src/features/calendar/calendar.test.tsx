import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { mockFetch, renderWithProviders } from '@/test/utils';
import type { CalendarItem } from './api';
import { buildRule, describeRule, groupClashes, occurrenceOf, parseRule, seriesOnly, splitTitle, toEventInput, visibleHours } from './utils';
import { MoveDialog } from './components/MoveDialog';
import { FilterPanel } from './components/FilterPanel';
import { EventForm } from './components/EventForm';

const base: CalendarItem = {
  id: 'MEETING:m1', sourceType: 'MEETING', sourceId: 'm1', title: 'Sprint review', start: '2026-12-21T04:30:00Z',
  end: '2026-12-21T05:30:00Z', allDay: false, category: 'WORK', color: null, fixed: false, recurring: false,
  movable: true, blocking: true, location: null, link: null, moduleId: null, detail: null,
};

describe('calendar utils', () => {
  it('builds and reads repeat rules', () => {
    const rule = buildRule({ freq: 'WEEKLY', interval: 2, days: ['WE', 'MO'], ends: 'count', count: 6, until: '' });
    expect(rule).toBe('FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE;COUNT=6');
    expect(parseRule(rule)).toMatchObject({ freq: 'WEEKLY', interval: 2, days: ['MO', 'WE'], ends: 'count', count: 6 });
    expect(buildRule({ freq: 'NONE', interval: 1, days: [], ends: 'never', count: 1, until: '' })).toBeNull();
    expect(describeRule(rule)).toBe('Every 2 weeks on Mon, Wed - 6 times');
    expect(describeRule('FREQ=DAILY;UNTIL=20270110')).toBe('Every day - until 2027-01-10');
    expect(describeRule(null)).toBe('Does not repeat');
  });

  it('maps items to coloured, draggable events', () => {
    const e = toEventInput(base);
    expect(e.backgroundColor).toBe('#d97706');
    expect(e.editable).toBe(true);
    const deadline = toEventInput({ ...base, sourceType: 'ASSIGNMENT', category: 'STUDY', end: base.start, movable: false });
    expect(deadline.end).toBeUndefined();
    expect(deadline.editable).toBe(false);
    expect(deadline.classNames).toContain('cal-deadline');
    expect(toEventInput({ ...base, fixed: true }).title).toContain('Sprint review');
  });

  it('draws a normal day and grows for early or late items', () => {
    const at = (h: number, m = 0) => new Date(2026, 11, 21, h, m).toISOString();
    expect(visibleHours([])).toEqual({ min: '07:00:00', max: '21:00:00' });
    expect(visibleHours([{ ...base, start: at(5, 30), end: at(6) }, { ...base, start: at(23, 59), end: at(23, 59) }])).toEqual({ min: '05:00:00', max: '24:30:00' });
    expect(visibleHours([{ ...base, allDay: true, start: at(0), end: at(0) }])).toEqual({ min: '07:00:00', max: '21:00:00' });
  });

  it('reads titles and shows a repeated overlap once', () => {
    expect(splitTitle('SE2020 Architecture (LECTURE)')).toEqual({ title: 'SE2020 Architecture', kind: 'Lecture' });
    expect(splitTitle('Gym (with Nimal)')).toEqual({ title: 'Gym (with Nimal)' });
    const other = { ...base, id: 'CUSTOM:c1', title: 'Gym' };
    const clash = { first: base, second: other, overlapMinutes: 30 };
    expect(groupClashes([clash, { ...clash, first: other, second: base }])).toEqual([{ ...clash, times: 2 }]);
  });

  it('knows occurrences and series-only items', () => {
    expect(occurrenceOf('SHIFT:s1@2026-12-21')).toBe('2026-12-21');
    expect(occurrenceOf('MEETING:m1')).toBeUndefined();
    expect(seriesOnly('LECTURE')).toBe(true);
    expect(seriesOnly('CUSTOM')).toBe(false);
  });
});

describe('MoveDialog', () => {
  it('warns about clashes and offers free alternatives', async () => {
    const onConfirm = vi.fn();
    renderWithProviders(
      <MoveDialog
        move={{
          item: { ...base, id: 'CUSTOM:c1@2026-12-21', sourceType: 'CUSTOM', recurring: true },
          start: base.start, end: base.end,
          check: { conflict: true, conflicts: [{ ...base, id: 'LECTURE:l1@2026-12-21', title: 'CS101 Lecture' }],
            alternatives: [{ start: '2026-12-21T07:00:00Z', end: '2026-12-21T08:00:00Z' }] },
        }}
        saving={false}
        error={null}
        onConfirm={onConfirm}
        onCancel={vi.fn()}
      />,
    );
    expect(screen.getByRole('alert')).toHaveTextContent('CS101 Lecture');
    await userEvent.click(screen.getByRole('radio', { name: 'All events' }));
    await userEvent.click(screen.getAllByRole('button').find((b) => b.textContent?.includes('-'))!);
    // choosing a free slot clears the clash warning
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Move' }));
    expect(onConfirm).toHaveBeenCalledWith({ start: '2026-12-21T07:00:00Z', end: '2026-12-21T08:00:00Z', scope: 'ALL', confirmFixed: false });
  });

  it('moves lectures as a whole series', () => {
    renderWithProviders(
      <MoveDialog move={{ item: { ...base, sourceType: 'LECTURE', recurring: true, fixed: true }, start: base.start, end: base.end, check: null }}
        saving={false} error={null} onConfirm={vi.fn()} onCancel={vi.fn()} />,
    );
    expect(screen.getByText(/every week moves/)).toBeInTheDocument();
    expect(screen.getByText(/fixed commitment/)).toBeInTheDocument();
    expect(screen.queryByRole('radio')).not.toBeInTheDocument();
  });
});

describe('FilterPanel', () => {
  it('hides a whole category or one module', async () => {
    const onChange = vi.fn();
    renderWithProviders(
      <FilterPanel hiddenTypes={[]} hiddenModules={[]} onChange={onChange}
        items={[{ ...base, id: 'LECTURE:l1', sourceType: 'LECTURE', category: 'STUDY', title: 'CS101 Programming', moduleId: 'mod1', color: '#123456' }]} />,
    );
    await userEvent.click(screen.getByLabelText('Work'));
    expect(onChange).toHaveBeenLastCalledWith({ hiddenTypes: ['MEETING', 'SHIFT', 'WORK_TASK'], hiddenModules: [] });
    await userEvent.click(screen.getByRole('button', { name: /More filters/ }));
    await userEvent.click(screen.getByRole('button', { name: 'CS101' }));
    expect(onChange).toHaveBeenLastCalledWith({ hiddenTypes: [], hiddenModules: ['mod1'] });
  });
});

describe('EventForm', () => {
  it('creates a repeating event', async () => {
    const spy = mockFetch(() => [201, { id: 'e1' }]);
    const onClose = vi.fn();
    renderWithProviders(<EventForm start="2026-12-21T12:30:00Z" end="2026-12-21T13:30:00Z" onClose={onClose} />);
    await userEvent.type(screen.getByLabelText('Title'), 'Gym');
    await userEvent.selectOptions(screen.getByLabelText('Repeats'), 'WEEKLY');
    await userEvent.click(screen.getByRole('button', { name: 'MO' }));
    await userEvent.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(onClose).toHaveBeenCalled());
    const [url, init] = spy.mock.calls[0];
    expect(String(url)).toContain('/api/calendar/custom');
    const body = JSON.parse(String((init as RequestInit).body));
    expect(body).toMatchObject({ title: 'Gym', recurrence: 'FREQ=WEEKLY;BYDAY=MO', allDay: false, start: '2026-12-21T12:30:00.000Z' });
  });
});
