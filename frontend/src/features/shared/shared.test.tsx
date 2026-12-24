import { sharedApi } from './api';
import { GroupDetailPage } from './pages/GroupDetailPage';
import { screen } from '@testing-library/react';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { balanceText, equalShare, splitRemainder } from './utils';
import { GroupsPage } from './pages/GroupsPage';

describe('shared expenses', () => {
  it('checks that a split adds up', () => {
    expect(splitRemainder('AMOUNT', 1800, [600, 600, 600])).toBe(0);
    expect(splitRemainder('AMOUNT', 1800, [1000, 500])).toBe(300);
    expect(splitRemainder('PERCENT', 999, [33.33, 33.33, 33.34])).toBe(0);
    expect(splitRemainder('PERCENT', 999, [60, 50])).toBe(-10);
  });

  it('previews equal shares and balance text', () => {
    expect(equalShare(1000, 3)).toBe(333.33);
    expect(balanceText(2000)).toEqual({ text: 'You are owed', tone: 'success' });
    expect(balanceText(-1600).tone).toBe('danger');
    expect(balanceText(0).text).toBe('Settled up');
  });

  it('lists groups with my balance and pending invitations', async () => {
    mockFetch((url) => url.endsWith('/invites')
      ? [200, [{ memberId: 'm', groupId: 'g2', groupName: 'Room 7', invitedByName: 'Kasun' }]]
      : [200, [{ id: 'g1', name: 'Boarding room 4', memberCount: 3, myBalance: -1600 }]]);
    renderWithProviders(<GroupsPage />);
    expect(await screen.findByText('Boarding room 4')).toBeInTheDocument();
    expect(screen.getByText('You owe')).toBeInTheDocument();
    expect(screen.getByText('Rs. 1,600')).toBeInTheDocument();
    expect(await screen.findByText('Room 7')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Join' })).toBeInTheDocument();
  });
});

describe('what the others owe', () => {
  const group = { id: 'g', name: 'Annex', createdBy: 'me', members: [], expenses: [], settlements: [], simplifiedDebts: [] };

  it('tells the payer that this money is still counted as theirs', async () => {
    vi.spyOn(sharedApi, 'detail').mockResolvedValue({ ...group, myBalance: 2000 });
    renderWithProviders(<GroupDetailPage />);
    expect(await screen.findByRole('note')).toHaveTextContent('You paid Rs. 2,000 for the others.');
  });

  it('says nothing when nobody owes me', async () => {
    vi.spyOn(sharedApi, 'detail').mockResolvedValue({ ...group, myBalance: -500 });
    renderWithProviders(<GroupDetailPage />);
    expect(await screen.findByRole('heading', { name: 'Annex' })).toBeInTheDocument();
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });
});
