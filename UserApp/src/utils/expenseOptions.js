export const CURRENCIES = ['GBP', 'USD', 'EUR', 'AUD', 'CAD'];

export const EXPENSE_TYPES = [
  'Travel',
  'Equipment',
  'Materials',
  'Services',
  'Software/Licenses',
  'Labour costs',
  'Utilities',
  'Miscellaneous',
];

export const PAYMENT_METHODS = [
  'Cash',
  'Credit Card',
  'Bank Transfer',
  'Cheque',
];

export const PAYMENT_STATUSES = ['Paid', 'Pending', 'Reimbursed'];

const EXPENSE_STATUS_COLORS = {
  Pending: { bg: '#FFFDE7', text: '#F9A825' },
  Paid: { bg: '#E8F5E9', text: '#2E7D32' },
  Reimbursed: { bg: '#E3F2FD', text: '#1565C0' },
  Approved: { bg: '#E8F5E9', text: '#2E7D32' },
  Rejected: { bg: '#FFEBEE', text: '#C62828' },
};

export function normalizeExpenseCode(value) {
  return (value || '').trim();
}

export function buildLegacySafeOptions(options, currentValue) {
  const trimmedValue = (currentValue || '').trim();
  if (!trimmedValue || options.includes(trimmedValue)) {
    return options;
  }
  return [trimmedValue, ...options];
}

export function getExpenseStatusStyle(status) {
  return EXPENSE_STATUS_COLORS[status] || { bg: '#F5F5F5', text: '#757575' };
}
