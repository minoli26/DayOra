import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { checkFile, fileSize } from './api';
import { MaterialsView } from './components/MaterialsView';

afterEach(() => vi.restoreAllMocks());

const material = { id: 'x', module: { id: 'm1', code: 'SE2020', name: 'A', color: '#6366f1' }, title: 'Week 3 Patterns', kind: 'SLIDES', fileName: 'w3.pptx',
  contentType: 'application/vnd.openxmlformats-officedocument.presentationml.presentation', sizeBytes: 2_500_000, weekNo: 3, notes: null, previewable: false, uploadedAt: '2026-12-01T10:00:00Z' };

describe('lecture materials', () => {
  it('validates type and size before uploading', () => {
    expect(checkFile({ type: 'application/pdf', size: 1000 })).toBeNull();
    expect(checkFile({ type: 'application/zip', size: 1000 })).toMatch(/PDF, PowerPoint/);
    expect(checkFile({ type: 'application/pdf', size: 26 * 1024 * 1024 })).toMatch(/25 MB/);
    expect(fileSize(2_500_000)).toBe('2.4 MB');
    expect(fileSize(2048)).toBe('2 KB');
  });

  it('lists files by week with download for slides', async () => {
    mockFetch(() => [200, [material]]);
    renderWithProviders(<MaterialsView moduleId="m1" />);
    expect(await screen.findByText('Week 3 Patterns')).toBeInTheDocument();
    expect(screen.getByText('Week 3')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Download Week 3 Patterns' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Preview Week 3 Patterns' })).not.toBeInTheDocument();
  });

  it('uploads through a presigned URL and registers the file', async () => {
    const calls: string[] = [];
    mockFetch((url, init) => {
      calls.push(`${init?.method ?? 'GET'} ${url}`);
      if (url.includes('/upload-url')) return [200, { key: 'users/u/materials/a.pdf', url: 'http://s3/put', method: 'PUT', headers: {}, expiresAt: '' }];
      if (url === 'http://s3/put') return [200, undefined];
      if (init?.method === 'POST') return [201, { ...material, id: 'n', kind: 'PDF', title: 'notes', previewable: true }];
      return [200, []];
    });
    renderWithProviders(<MaterialsView moduleId="m1" />);
    const file = new File(['%PDF'], 'notes.pdf', { type: 'application/pdf' });
    fireEvent.change(screen.getByLabelText('Material file'), { target: { files: [file] } });
    await waitFor(() => expect(calls).toContain('POST /api/modules/m1/materials'));
    expect(calls).toContain('PUT http://s3/put');
  });

  it('rejects unsupported files without calling the server', async () => {
    const fetch = mockFetch(() => [200, []]);
    renderWithProviders(<MaterialsView moduleId="m1" />);
    await screen.findByText('No lecture materials yet');
    fetch.mockClear();
    fireEvent.change(screen.getByLabelText('Material file'), { target: { files: [new File(['x'], 'a.zip', { type: 'application/zip' })] } });
    expect(await screen.findByRole('alert')).toHaveTextContent(/PDF, PowerPoint/);
    expect(fetch).not.toHaveBeenCalled();
  });
});
