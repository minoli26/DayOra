import { Receipt, Tags, Wallet } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { MoneyWidget } from './widgets/MoneyWidget';
import { lazyPage } from '@/app/lazyPage';

/** E02 Finance - transactions, categories, wallets, quick-add and receipts. */
const transactionsModule: FeatureModule = {
  id: 'transactions',
  routes: [
    { path: 'transactions', element: lazyPage(() => import('./pages/TransactionsPage'), 'TransactionsPage') },
    { path: 'categories', element: lazyPage(() => import('./pages/CategoriesPage'), 'CategoriesPage') },
    { path: 'wallets', element: lazyPage(() => import('./pages/WalletsPage'), 'WalletsPage') },
  ],
  nav: [
    { to: '/transactions', label: 'Transactions', description: 'Every income and expense', icon: Receipt, order: 100, mobile: true, section: 'finance' },
    { to: '/wallets', label: 'Wallets', description: 'Cash, bank and card balances', icon: Wallet, order: 110, section: 'finance' },
    { to: '/categories', label: 'Categories', description: 'Organise how spending is grouped', icon: Tags, order: 190, section: 'finance' },
  ],
  dashboardWidgets: [{ id: 'money', order: 10, span: 2, component: MoneyWidget }],
};

export default transactionsModule;
