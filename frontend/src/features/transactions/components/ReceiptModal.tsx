import { useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ImageUp, Trash2 } from 'lucide-react';
import { Button, ErrorBanner, Modal, Spinner } from '@/components/ui';
import { uploadToPresignedUrl } from '@/lib/api';
import { txApi, type Transaction } from '../api';

const MAX_BYTES = 5 * 1024 * 1024;

/** Attach / view / remove a receipt photo (E02-09). Files go straight to S3/MinIO with a presigned URL. */
export function ReceiptModal({ transaction, onClose }: { transaction: Transaction | null; onClose: () => void }) {
  const qc = useQueryClient();
  const input = useRef<HTMLInputElement>(null);
  const [error, setError] = useState<unknown>(null);
  const id = transaction?.id;
  const { data, isLoading } = useQuery({ queryKey: ['transactions', 'one', id], queryFn: () => txApi.get(id!), enabled: Boolean(id) });

  const upload = useMutation({
    mutationFn: async (file: File) => {
      if (!file.type.startsWith('image/')) throw new Error('Choose an image (JPG, PNG or WebP).');
      if (file.size > MAX_BYTES) throw new Error('The image must be smaller than 5 MB.');
      const presigned = await txApi.receiptUploadUrl(id!, file);
      await uploadToPresignedUrl(presigned, file);
      return txApi.attachReceipt(id!, presigned.key);
    },
    onSuccess: (tx) => {
      setError(null);
      qc.setQueryData(['transactions', 'one', id], tx);
      qc.invalidateQueries({ queryKey: ['transactions'] });
    },
    onError: setError,
  });
  const remove = useMutation({
    mutationFn: () => txApi.removeReceipt(id!),
    onSuccess: (tx) => {
      qc.setQueryData(['transactions', 'one', id], tx);
      qc.invalidateQueries({ queryKey: ['transactions'] });
    },
  });

  return (
    <Modal open={Boolean(transaction)} onClose={onClose} title="Receipt" description={transaction?.note ?? transaction?.categoryName ?? undefined}>
      {isLoading ? <Spinner /> : (
        <div className="flex flex-col gap-4">
          <ErrorBanner error={error} />
          {data?.receiptUrl ? (
            <a href={data.receiptUrl} target="_blank" rel="noreferrer" className="block overflow-hidden rounded-xl border border-border">
              <img src={data.receiptUrl} alt="Receipt" className="max-h-96 w-full object-contain bg-surface-2" />
            </a>
          ) : (
            <p className="text-sm text-muted">No receipt attached yet. Add a photo as proof of payment.</p>
          )}
          <input ref={input} type="file" accept="image/jpeg,image/png,image/webp" capture="environment" className="hidden"
                 onChange={(e) => { const f = e.target.files?.[0]; if (f) upload.mutate(f); e.target.value = ''; }} />
          <div className="flex gap-2">
            <Button icon={<ImageUp className="h-4 w-4" />} onClick={() => input.current?.click()} loading={upload.isPending}>
              {data?.receiptUrl ? 'Replace photo' : 'Add photo'}
            </Button>
            {data?.receiptUrl && (
              <Button variant="secondary" icon={<Trash2 className="h-4 w-4" />} onClick={() => remove.mutate()} loading={remove.isPending}>
                Remove
              </Button>
            )}
          </div>
        </div>
      )}
    </Modal>
  );
}
