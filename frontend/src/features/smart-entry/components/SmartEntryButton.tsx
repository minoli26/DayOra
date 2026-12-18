import { useState } from 'react';
import { Wand2 } from 'lucide-react';
import { Button, Modal } from '@/components/ui';
import { SmartEntryPanel } from '../pages/SmartEntryPage';

/** "Smart entry" button that opens the type / speak / scan-a-receipt panel in a pop-up (used on Transactions). */
export function SmartEntryButton() {
  const [open, setOpen] = useState(false);
  return (
    <>
      <Button icon={<Wand2 className="h-4 w-4" />} onClick={() => setOpen(true)}>Smart entry</Button>
      <Modal open={open} onClose={() => setOpen(false)} size="lg" title="Smart entry"
             description="Type, say or photograph what you spent. Check the details, then save.">
        <SmartEntryPanel />
      </Modal>
    </>
  );
}
