import { useState, type FormEvent } from 'react';
import { useMutation } from '@tanstack/react-query';
import { FileJson, FileSpreadsheet, Trash2 } from 'lucide-react';
import { Button, Card, CardHeader, ErrorBanner, Input, Modal, PageHeader } from '@/components/ui';
import { queue, responses } from '@/features/offline/db';
import { queryClient } from '@/lib/queryClient';
import { useAuthStore } from '@/stores/authStore';
import { accountApi } from './api';

/** Nothing of the account may stay on the device either. Blocked storage must not keep the user logged in. */
async function forgetOnDevice(userId: string | undefined) {
  await Promise.allSettled([responses.clear(), userId ? queue.clear(userId) : undefined]);
  useAuthStore.getState().clear();
  queryClient.clear();
}

/** E29-03: download everything DayOra stores about the user, or delete the account. */
export function YourDataPage() {
  const [deleting, setDeleting] = useState(false);
  const json = useMutation({ mutationFn: () => accountApi.export('JSON') });
  const csv = useMutation({ mutationFn: () => accountApi.export('CSV') });

  return (
    <div className="flex flex-col gap-4">
      <PageHeader title="Your data" description="What you enter in DayOra belongs to you. Take a copy with you or delete it at any time." />

      <Card>
        <CardHeader title="Download your data" subtitle="Your profile, money, study, work and personal entries. Uploaded files are listed by name; download them from their own pages." />
        <div className="flex flex-wrap gap-2">
          <Button variant="secondary" icon={<FileSpreadsheet className="h-4 w-4" />} loading={csv.isPending} onClick={() => csv.mutate()}>CSV files for Excel (ZIP)</Button>
          <Button variant="secondary" icon={<FileJson className="h-4 w-4" />} loading={json.isPending} onClick={() => json.mutate()}>One JSON file</Button>
        </div>
        <ErrorBanner error={csv.error ?? json.error} />
      </Card>

      <Card>
        <CardHeader title="Delete your account" subtitle="Deletes your entries and uploaded files for good. Expenses you shared with a group stay there for the other members, without your name." />
        <Button variant="danger" icon={<Trash2 className="h-4 w-4" />} onClick={() => setDeleting(true)}>Delete account</Button>
      </Card>

      {deleting && <DeleteAccountModal onClose={() => setDeleting(false)} />}
    </div>
  );
}

function DeleteAccountModal({ onClose }: { onClose: () => void }) {
  const userId = useAuthStore((s) => s.user?.id);
  const [password, setPassword] = useState('');
  const remove = useMutation({
    mutationFn: () => accountApi.delete(password),
    // clearing the session brings the user to the login page
    onSuccess: () => forgetOnDevice(userId),
  });
  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (password) remove.mutate();
  };
  return (
    <Modal open onClose={onClose} size="sm" title="Delete your account?" description="This can't be undone. Download your data first if you want to keep it."
           footer={<>
             <Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button variant="danger" type="submit" form="delete-account" disabled={!password} loading={remove.isPending}>Delete everything</Button>
           </>}>
      <form id="delete-account" className="flex flex-col gap-3" onSubmit={submit}>
        <Input label="Your password" type="password" autoComplete="current-password" maxLength={100} value={password} onChange={(e) => setPassword(e.target.value)} />
        <ErrorBanner error={remove.error} />
      </form>
    </Modal>
  );
}
