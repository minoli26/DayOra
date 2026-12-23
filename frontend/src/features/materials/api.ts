import { api, uploadToPresignedUrl } from '@/lib/api';
import type { PresignedUpload } from '@/features/transactions/api';

export type MaterialKind = 'PDF' | 'SLIDES' | 'DOCUMENT' | 'IMAGE';

export interface Material {
  id: string;
  module: { id: string; code: string; name: string; color: string } | null;
  title: string;
  kind: MaterialKind;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  weekNo: number | null;
  notes: string | null;
  previewable: boolean;
  uploadedAt: string;
}

/** E12-02 text extraction state of a file. */
export type IndexStatus = 'NONE' | 'PENDING' | 'INDEXING' | 'READY' | 'EMPTY' | 'FAILED';
export interface IndexInfo {
  materialId: string;
  status: IndexStatus;
  pages: number;
  chunks: number;
  error: string | null;
  indexedAt: string | null;
}

export const MAX_BYTES = 25 * 1024 * 1024;
export const ALLOWED_TYPES: Record<string, MaterialKind> = {
  'application/pdf': 'PDF',
  'application/vnd.openxmlformats-officedocument.presentationml.presentation': 'SLIDES',
  'application/vnd.ms-powerpoint': 'SLIDES',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document': 'DOCUMENT',
  'application/msword': 'DOCUMENT',
  'image/jpeg': 'IMAGE',
  'image/png': 'IMAGE',
  'image/webp': 'IMAGE',
};
export const ACCEPT = '.pdf,.ppt,.pptx,.doc,.docx,.jpg,.jpeg,.png,.webp';
export const KIND_LABEL: Record<MaterialKind, string> = { PDF: 'PDF', SLIDES: 'Slides', DOCUMENT: 'Document', IMAGE: 'Image' };

/** Returns an error message, or null when the file can be uploaded. */
export function checkFile(file: { type: string; size: number }): string | null {
  if (!ALLOWED_TYPES[file.type]) return 'Upload a PDF, PowerPoint, Word document or image.';
  if (file.size > MAX_BYTES) return 'Files can be at most 25 MB.';
  if (file.size <= 0) return 'The file is empty.';
  return null;
}

export function fileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export const materialsApi = {
  list: (moduleId?: string) => api<Material[]>('/api/materials', { query: { moduleId } }),
  update: (id: string, req: { title: string; weekNo?: number | null; notes?: string }) => api<Material>(`/api/materials/${id}`, { method: 'PUT', body: req }),
  link: (id: string) => api<{ url: string }>(`/api/materials/${id}/link`),
  remove: (id: string) => api<void>(`/api/materials/${id}`, { method: 'DELETE' }),
  indexes: (moduleId?: string) => api<IndexInfo[]>('/api/materials/indexes', { query: { moduleId } }),
  index: (id: string) => api<IndexInfo>(`/api/materials/${id}/index`, { method: 'POST' }),
  /** E12-03 swap the file of a material; it is read again for quizzes and "Ask my notes". */
  replace: async (m: Material, file: File) => {
    const moduleId = m.module?.id ?? '';
    const p = await api<PresignedUpload>(`/api/modules/${moduleId}/materials/upload-url`, {
      method: 'POST', body: { fileName: file.name, contentType: file.type, size: file.size },
    });
    await uploadToPresignedUrl(p, file);
    return api<Material>(`/api/materials/${m.id}/file`, {
      method: 'PUT', body: { key: p.key, fileName: file.name, contentType: file.type, size: file.size },
    });
  },
  /** Opens a material in a new tab, at a page for PDFs (source links of quizzes and answers). */
  openAt: async (id: string, page?: number | null) => {
    const { url } = await api<{ url: string }>(`/api/materials/${id}/link`);
    window.open(page ? `${url}#page=${page}` : url, '_blank', 'noopener');
  },
  /** Presign, upload straight to storage, then register the file. */
  upload: async (moduleId: string, file: File, weekNo?: number) => {
    const p = await api<PresignedUpload>(`/api/modules/${moduleId}/materials/upload-url`, {
      method: 'POST', body: { fileName: file.name, contentType: file.type, size: file.size },
    });
    await uploadToPresignedUrl(p, file);
    return api<Material>(`/api/modules/${moduleId}/materials`, {
      method: 'POST', body: { key: p.key, fileName: file.name, contentType: file.type, size: file.size, weekNo },
    });
  },
};
