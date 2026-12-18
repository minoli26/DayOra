import { parseBill, splitEntries } from './quickAdd';

describe('bills smart entry parser', () => {
  it('splits by line and comma but keeps 25,000 together', () => {
    expect(splitEntries('rent 25,000 on 5th, phone 1500 on 5th\nrouter 3000')).toEqual(['rent 25,000 on 5th', 'phone 1500 on 5th', 'router 3000']);
  });

  it('reads name, amount and due day', () => {
    expect(parseBill('rent 25,000 on 5th')).toEqual({ name: 'Rent', amount: 25000, dueDay: 5, direction: 'EXPENSE', incomeType: null });
    expect(parseBill('phone package 1.5k on the 10th')).toMatchObject({ name: 'Phone package', amount: 1500, dueDay: 10 });
    expect(parseBill('Router package Rs. 3000 every month on 5')).toMatchObject({ name: 'Router package', amount: 3000, dueDay: 5 });
  });

  it('spots income and defaults the day to today', () => {
    expect(parseBill('salary 80k on 25th')).toMatchObject({ name: 'Salary', amount: 80000, dueDay: 25, direction: 'INCOME', incomeType: 'SALARY' });
    expect(parseBill('netflix 1200', new Date(2026, 11, 18))).toMatchObject({ name: 'Netflix', dueDay: 18, direction: 'EXPENSE' });
  });
});
