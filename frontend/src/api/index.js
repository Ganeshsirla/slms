import { api } from './client.js';

export const authApi = {
  login: (payload) => api.post('/auth/login', payload),
  register: (payload) => api.post('/auth/register', payload),
  me: () => api.get('/auth/me'),
  changePassword: (payload) => api.post('/auth/change-password', payload),
};

export const booksApi = {
  list: (params) => api.get('/books', { params }),
  search: (params) => api.get('/books/search', { params }),
  get: (id) => api.get(`/books/${id}`),
  copies: (id) => api.get(`/books/${id}/copies`),
  create: (payload) => api.post('/books', payload),
  update: (id, payload) => api.put(`/books/${id}`, payload),
  remove: (id) => api.delete(`/books/${id}`),
  addCopy: (bookId, payload) => api.post(`/books/${bookId}/copies`, payload),
  updateCopy: (copyId, payload) => api.put(`/books/copies/${copyId}`, payload),
  lookupIsbn: (isbn) => api.get(`/books/isbn/${encodeURIComponent(isbn)}`),
  categories: () => api.get('/categories'),
  createCategory: (name) => api.post('/categories', { name }),
  reviews: (bookId) => api.get(`/books/${bookId}/reviews`),
  addReview: (bookId, payload) => api.post(`/books/${bookId}/reviews`, payload),
};

export const loansApi = {
  issue: (payload) => api.post('/loans', payload),
  returnLoan: (id, payload) => api.put(`/loans/${id}/return`, payload || {}),
  renew: (id) => api.put(`/loans/${id}/renew`),
  list: (params) => api.get('/loans', { params }),
  overdue: () => api.get('/loans/overdue'),
  atRisk: (limit = 20) => api.get('/loans/at-risk', { params: { limit } }),
  mine: () => api.get('/loans/me'),
  myActive: () => api.get('/loans/me/active'),
};

export const reservationsApi = {
  create: (bookId) => api.post('/reservations', { bookId }),
  cancel: (id) => api.delete(`/reservations/${id}`),
  mine: () => api.get('/reservations/me'),
  queue: (bookId) => api.get(`/reservations/book/${bookId}`),
};

export const finesApi = {
  mine: () => api.get('/fines/me'),
  mySummary: () => api.get('/fines/me/summary'),
  list: (params) => api.get('/fines', { params }),
  settle: (id, method) => api.put(`/fines/${id}/settle`, { method }),
  waive: (id, note) => api.put(`/fines/${id}/waive`, { note }),
};

export const recommendationsApi = {
  mine: () => api.get('/recommendations/me'),
};

export const notificationsApi = {
  list: (params) => api.get('/notifications', { params }),
  unread: () => api.get('/notifications/unread-count'),
  markRead: (id) => api.put(`/notifications/${id}/read`),
  markAll: () => api.put('/notifications/read-all'),
};

export const membersApi = {
  list: (params) => api.get('/members', { params }),
  pending: () => api.get('/members/pending'),
  get: (id) => api.get(`/members/${id}`),
  approve: (id, payload) => api.put(`/members/${id}/approve`, payload || {}),
  update: (id, payload) => api.put(`/members/${id}`, payload),
};

export const adminApi = {
  dashboard: () => api.get('/admin/dashboard'),
  acquisitions: () => api.get('/admin/reports/acquisitions'),
  settings: () => api.get('/admin/settings'),
  updateSetting: (key, value) => api.put(`/admin/settings/${encodeURIComponent(key)}`, { value }),
  audit: (params) => api.get('/admin/audit', { params }),
  users: (params) => api.get('/admin/users', { params }),
  updateRole: (id, role) => api.put(`/admin/users/${id}/role`, { role }),
  nudge: (loanId, message) => api.post(`/admin/loans/${loanId}/nudge`, { message }),
  async downloadCsv(type, month) {
    const response = await api.get(`/admin/reports/${type}/csv`, {
      params: { month },
      responseType: 'blob',
    });
    const url = URL.createObjectURL(response.data);
    const link = document.createElement('a');
    link.href = url;
    link.download = `${type}-${new Date().toISOString().slice(0, 10)}.csv`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  },
};

export const qrUrl = (kind, identifier, size = 200) =>
  `/api/v1/qr/${kind}/${encodeURIComponent(identifier)}?size=${size}`;
