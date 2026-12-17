import type { ReactNode } from 'react';
import { DndContext, KeyboardSensor, PointerSensor, useDraggable, useDroppable, useSensor, useSensors, type DragEndEvent } from '@dnd-kit/core';
import { cn } from '@/lib/cn';
import type { Task } from '../api';
import { TaskCard } from './TaskCard';

export interface Lane { key: string; title: ReactNode; hint?: string; className?: string; tasks: Task[] }

function DraggableCard({ task, onOpen }: { task: Task; onOpen: (t: Task) => void }) {
  const { attributes, listeners, setNodeRef, transform, isDragging } = useDraggable({ id: task.id });
  const style = transform ? { transform: `translate3d(${transform.x}px, ${transform.y}px, 0)` } : undefined;
  return (
    <div ref={setNodeRef} style={style} {...listeners} {...attributes} aria-roledescription="draggable task"
         className={cn('cursor-grab touch-none', isDragging && 'relative z-10 opacity-80')}>
      <TaskCard task={task} onOpen={onOpen} />
    </div>
  );
}

function DropLane({ lane, onOpen, footer }: { lane: Lane; onOpen: (t: Task) => void; footer?: ReactNode }) {
  const { setNodeRef, isOver } = useDroppable({ id: lane.key });
  return (
    <section ref={setNodeRef} aria-label={typeof lane.title === 'string' ? lane.title : lane.key}
             className={cn('flex min-h-40 flex-col gap-2 rounded-2xl border p-3 transition-colors', lane.className ?? 'border-border bg-surface-2/50', isOver && 'ring-2 ring-brand')}>
      <header className="flex items-baseline justify-between">
        <h3 className="text-sm font-semibold">{lane.title}</h3>
        <span className="text-xs text-muted">{lane.hint ? `${lane.hint} - ` : ''}{lane.tasks.length}</span>
      </header>
      {lane.tasks.map((t) => <DraggableCard key={t.id} task={t} onOpen={onOpen} />)}
      {footer}
    </section>
  );
}

/**
 * Shared drag-and-drop surface for the Kanban board (E15-03) and the Eisenhower matrix (E15-05).
 * Cards can be dragged with a pointer or picked up with Space / Enter and moved with the arrow keys.
 */
export function DragLanes({ lanes, onMove, onOpen, columns, laneFooter }: {
  lanes: Lane[];
  onMove: (taskId: string, laneKey: string) => void;
  onOpen: (t: Task) => void;
  columns: string;
  laneFooter?: (lane: Lane) => ReactNode;
}) {
  const sensors = useSensors(useSensor(PointerSensor, { activationConstraint: { distance: 6 } }), useSensor(KeyboardSensor));
  const end = (e: DragEndEvent) => {
    const to = e.over?.id;
    if (!to) return;
    const from = lanes.find((l) => l.tasks.some((t) => t.id === e.active.id));
    if (from?.key !== to) onMove(String(e.active.id), String(to));
  };
  return (
    <DndContext sensors={sensors} onDragEnd={end}>
      <div className={cn('grid gap-3', columns)}>
        {lanes.map((l) => <DropLane key={l.key} lane={l} onOpen={onOpen} footer={laneFooter?.(l)} />)}
      </div>
    </DndContext>
  );
}
