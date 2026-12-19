import { api, download } from '@/lib/api';

export type ExportFormat = 'JSON' | 'CSV';

export const accountApi = {
  export: (format: ExportFormat) => download('/api/account/export', { format }, format === 'CSV' ? 'dayora-data.zip' : 'dayora-data.json'),
  delete: (password: string) => api<void>('/api/account/delete', { method: 'POST', body: { password } }),
};
