import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Mail, Plus, Users, X } from 'lucide-react';
import { Badge, Button, Card, EmptyState, ErrorBanner, Input, Modal, PageHeader, Spinner } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { sharedApi } from '../api';
import { balanceText } from '../utils';

/** E06-01: roommate groups and invitations. */
export function GroupsPage() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const { data: groups = [], isLoading } = useQuery({ queryKey: ['groups'], queryFn: sharedApi.groups });
  const { data: invites = [] } = useQuery({ queryKey: ['groups', 'invites'], queryFn: sharedApi.invites });
  const [creating, setCreating] = useState(false);
  const refresh = () => qc.invalidateQueries({ queryKey: ['groups'] });
  const accept = useMutation({ mutationFn: sharedApi.accept, onSuccess: (g) => { refresh(); navigate(`/groups/${g.id}`); } });
  const decline = useMutation({ mutationFn: sharedApi.decline, onSuccess: refresh });

  return (
    <div>
      <PageHeader title="Shared expenses" description="Split boarding bills and group meals with roommates, and see who owes whom."
                  actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setCreating(true)}>New group</Button>} />
      {invites.length > 0 && (
        <Card className="mb-4 border-brand/40">
          <p className="mb-3 flex items-center gap-2 font-medium"><Mail className="h-4 w-4 text-brand" /> Invitations</p>
          <ul className="flex flex-col gap-2">
            {invites.map((i) => (
              <li key={i.memberId} className="flex flex-wrap items-center gap-2">
                <span className="flex-1 text-sm"><strong>{i.groupName}</strong>{i.invitedByName && <span className="text-muted"> from {i.invitedByName}</span>}</span>
                <Button size="sm" onClick={() => accept.mutate(i.memberId)} loading={accept.isPending}>Join</Button>
                <Button size="sm" variant="ghost" onClick={() => decline.mutate(i.memberId)}>Decline</Button>
              </li>
            ))}
          </ul>
        </Card>
      )}
      {isLoading ? <Spinner /> : groups.length === 0 ? (
        <EmptyState icon={<Users className="h-8 w-8" />} title="No groups yet" description="Create a group for your boarding room and invite your roommates by email."
                    action={<Button onClick={() => setCreating(true)}>Create a group</Button>} />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          {groups.map((g) => {
            const b = balanceText(g.myBalance);
            return (
              <Link key={g.id} to={`/groups/${g.id}`} className="card block p-5 transition-colors hover:border-brand">
                <div className="flex items-center gap-3">
                  <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand/10 text-brand"><Users className="h-5 w-5" /></span>
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-semibold">{g.name}</p>
                    <p className="text-xs text-muted">{g.memberCount} member{g.memberCount === 1 ? '' : 's'}</p>
                  </div>
                </div>
                <div className="mt-4 flex items-center justify-between">
                  <Badge tone={b.tone}>{b.text}</Badge>
                  {b.tone !== 'neutral' && <span className="font-semibold">{formatLKR(Math.abs(g.myBalance))}</span>}
                </div>
              </Link>
            );
          })}
        </div>
      )}
      <CreateGroupModal open={creating} onClose={() => setCreating(false)} />
    </div>
  );
}

function CreateGroupModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [emails, setEmails] = useState<string[]>([]);
  const addEmail = () => {
    const e = email.trim().toLowerCase();
    if (/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(e) && !emails.includes(e)) setEmails([...emails, e]);
    setEmail('');
  };
  const create = useMutation({
    mutationFn: () => sharedApi.create(name.trim(), emails),
    onSuccess: (g) => { qc.invalidateQueries({ queryKey: ['groups'] }); setName(''); setEmails([]); onClose(); navigate(`/groups/${g.id}`); },
  });
  return (
    <Modal open={open} onClose={onClose} title="New group"
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => create.mutate()} disabled={!name.trim()} loading={create.isPending}>Create</Button></>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={create.error} />
        <Input label="Group name" value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g. Boarding room 4" />
        <div>
          <div className="flex items-end gap-2">
            <div className="flex-1">
              <Input label="Invite roommates by email" type="email" value={email} onChange={(e) => setEmail(e.target.value)}
                     onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); addEmail(); } }} placeholder="friend@email.com" />
            </div>
            <Button variant="secondary" onClick={addEmail}>Add</Button>
          </div>
          <p className="mt-1 text-xs text-muted">They must accept the invitation before joining.</p>
          <div className="mt-2 flex flex-wrap gap-2">
            {emails.map((e) => (
              <Badge key={e} tone="brand">{e}
                <button type="button" aria-label={`Remove ${e}`} onClick={() => setEmails(emails.filter((x) => x !== e))}><X className="h-3 w-3" /></button>
              </Badge>
            ))}
          </div>
        </div>
      </div>
    </Modal>
  );
}
