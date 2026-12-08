import axios from 'axios';

const ACCESS_KEY = 'slms.access';
const REFRESH_KEY = 'slms.refresh';
const USER_KEY = 'slms.user';

export const tokenStore = {
  access: () => localStorage.getItem(ACCESS_KEY),
  refresh: () => localStorage.getItem(REFRESH_KEY),
  user: () => {
    try {
      return JSON.parse(localStorage.getItem(USER_KEY) || 'null');
    } catch {
      return null;
    }
  },
  save: (auth) => {
    localStorage.setItem(ACCESS_KEY, auth.accessToken);
    localStorage.setItem(REFRESH_KEY, auth.refreshToken);
    localStorage.setItem(USER_KEY, JSON.stringify(auth.user));
  },
  saveUser: (user) => localStorage.setItem(USER_KEY, JSON.stringify(user)),
  clear: () => {
    localStorage.removeItem(ACCESS_KEY);
    localStorage.removeItem(REFRESH_KEY);
    localStorage.removeItem(USER_KEY);
  },
};

// Same-origin by default (nginx/Vite proxy in front of the API). Set VITE_API_BASE_URL at build
// time when the static build is hosted somewhere other than the API, e.g. https://slms-api.up.railway.app
export const API_BASE = `${(import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '')}/api/v1`;

export const api = axios.create({ baseURL: API_BASE });

api.interceptors.request.use((config) => {
  const token = tokenStore.access();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let refreshInFlight = null;

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const { config, response } = error;
    const shouldRefresh =
      response?.status === 401 &&
      config &&
      !config._retried &&
      !config.url?.includes('/auth/login') &&
      !config.url?.includes('/auth/refresh') &&
      Boolean(tokenStore.refresh());

    if (!shouldRefresh) {
      return Promise.reject(error);
    }
    config._retried = true;
    try {
      refreshInFlight =
        refreshInFlight ||
        axios.post(`${API_BASE}/auth/refresh`, { refreshToken: tokenStore.refresh() });
      const { data } = await refreshInFlight;
      refreshInFlight = null;
      tokenStore.save(data);
      config.headers.Authorization = `Bearer ${data.accessToken}`;
      return api(config);
    } catch (refreshError) {
      refreshInFlight = null;
      tokenStore.clear();
      window.dispatchEvent(new Event('slms:logout'));
      return Promise.reject(refreshError);
    }
  },
);

export function errorMessage(error, fallback = 'Something went wrong. Please try again.') {
  const data = error?.response?.data;
  if (data?.fieldErrors?.length) {
    return data.fieldErrors.map((field) => field.message).join(' · ');
  }
  if (data?.message) {
    return data.message;
  }
  if (error?.code === 'ERR_NETWORK') {
    return 'Cannot reach the server. Is the backend running?';
  }
  return fallback;
}
