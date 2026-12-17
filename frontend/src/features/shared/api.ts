import { api } from '@/lib/api';

export type SplitType = 'EQUAL' | 'AMOUNT' | 'PERCENT';
export type MemberStatus = 'INVITED' | 'ACTIVE' | 'LEFT' | 'DECLINED';

export interface Member {
  memberId: string;
  userId: string | null;
  name: string | null;
  email: string;
  status: MemberStatus;
  balance: number;
}

export interface Share {
  shareId: string;
  userId: string;
  name: string | null;
  amount: number;
  percent: number | null;
  recordedAsExpense: boolean;
}

export interface SharedExpense {
  id: string;
  description: string;
  amount: number;
  date: string;
  paidBy: string;
  paidByName: string | null;
  splitType: SplitType;
  shares: Share[];
  createdAt: string;
}

export interface Settlement {
  id: string;
  fromUserId: string;
  fromName: string | null;
  toUserId: string;
  toName: string | null;
  amount: number;
  date: string;
  note: string | null;
}

export interface Debt {
  fromUserId: string;
  fromName: string | null;
  toUserId: string;
  toName: string | null;
  amount: number;
}

export interface GroupSummary {
  id: string;
  name: string;
  memberCount: number;
  myBalance: number;
}

export interface GroupDetail {
  id: string;
  name: string;
  createdBy: string;
  myBalance: number;
  members: Member[];
  expenses: SharedExpense[];
  settlements: Settlement[];
  simplifiedDebts: Debt[];
}

export interface Invite {
  memberId: string;
  groupId: string;
  groupName: string;
  invitedByName: string | null;
}

export interface SharedExpenseRequest {
  description: string;
  amount: number;
  paidBy?: string;
  date?: string;
  splitType: SplitType;
  participants?: string[];
  shares?: { userId: string; amount?: number; percent?: number }[];
  categoryId?: string | null;
}

export const sharedApi = {
  groups: () => api<GroupSummary[]>('/api/groups'),
  create: (name: string, inviteEmails: string[]) => api<GroupDetail>('/api/groups', { method: 'POST', body: { name, inviteEmails } }),
  detail: (id: string) => api<GroupDetail>(`/api/groups/${id}`),
  invite: (id: string, email: string) => api<Member>(`/api/groups/${id}/invites`, { method: 'POST', body: { email } }),
  invites: () => api<Invite[]>('/api/groups/invites'),
  accept: (memberId: string) => api<GroupDetail>(`/api/groups/invites/${memberId}/accept`, { method: 'POST' }),
  decline: (memberId: string) => api<void>(`/api/groups/invites/${memberId}/decline`, { method: 'POST' }),
  leave: (id: string) => api<void>(`/api/groups/${id}/leave`, { method: 'POST' }),
  addExpense: (id: string, req: SharedExpenseRequest) => api<GroupDetail>(`/api/groups/${id}/expenses`, { method: 'POST', body: req }),
  recordMyShare: (id: string, expenseId: string, categoryId: string) =>
    api<GroupDetail>(`/api/groups/${id}/expenses/${expenseId}/record-my-share`, { method: 'POST', body: { categoryId } }),
  settle: (id: string, req: { fromUserId?: string; toUserId: string; amount: number; note?: string }) =>
    api<GroupDetail>(`/api/groups/${id}/settlements`, { method: 'POST', body: req }),
};
