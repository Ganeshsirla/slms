export const formatDate = (value) => {
  if (!value) return '—';
  return new Date(value).toLocaleDateString('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  });
};

export const formatDateTime = (value) => {
  if (!value) return '—';
  return new Date(value).toLocaleString('en-GB', {
    day: '2-digit',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  });
};

export const money = (value) => `₹${Number(value ?? 0).toFixed(2)}`;

export const initials = (title = '') =>
  title
    .replace(/[^\p{L}\p{N} ]/gu, '')
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((word) => word[0])
    .join('')
    .toUpperCase() || 'BK';

export const dueInfo = (dueAt) => {
  if (!dueAt) return { days: 0, label: '—', tone: 'neutral' };
  const due = new Date(dueAt);
  const today = new Date();
  const days = Math.ceil((due.setHours(0, 0, 0, 0) - today.setHours(0, 0, 0, 0)) / 86400000);
  if (days < 0) return { days, label: `${Math.abs(days)} day${Math.abs(days) === 1 ? '' : 's'} overdue`, tone: 'danger' };
  if (days === 0) return { days, label: 'Due today', tone: 'warning' };
  if (days <= 2) return { days, label: `Due in ${days} day${days === 1 ? '' : 's'}`, tone: 'warning' };
  return { days, label: `Due in ${days} days`, tone: 'success' };
};

export const toneFor = (status) => {
  switch (status) {
    case 'AVAILABLE':
    case 'ACTIVE':
    case 'PAID':
    case 'RETURNED':
    case 'LOW':
    case 'FULFILLED':
    case 'BUY_MORE':
      return 'success';
    case 'ON_LOAN':
    case 'PENDING':
    case 'MEDIUM':
    case 'UNPAID':
    case 'STEADY':
      return 'warning';
    case 'OVERDUE':
    case 'HIGH':
    case 'LOST':
    case 'DAMAGED':
    case 'BLOCKED':
    case 'WEED':
      return 'danger';
    case 'RESERVED':
    case 'READY':
    case 'WAIVED':
      return 'info';
    default:
      return 'neutral';
  }
};

export const titleCase = (value = '') =>
  value
    .toString()
    .toLowerCase()
    .split(/[\s_]+/)
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
    .join(' ');
