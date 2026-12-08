import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { authApi } from '../api/index.js';
import { tokenStore } from '../api/client.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => tokenStore.user());
  const [ready, setReady] = useState(false);

  useEffect(() => {
    let active = true;
    if (!tokenStore.access()) {
      setReady(true);
      return () => {
        active = false;
      };
    }
    authApi
      .me()
      .then(({ data }) => {
        if (!active) return;
        setUser(data);
        tokenStore.saveUser(data);
      })
      .catch(() => {
        if (!active) return;
        tokenStore.clear();
        setUser(null);
      })
      .finally(() => {
        if (active) setReady(true);
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    const onLogout = () => setUser(null);
    window.addEventListener('slms:logout', onLogout);
    return () => window.removeEventListener('slms:logout', onLogout);
  }, []);

  const login = useCallback(async (email, password) => {
    const { data } = await authApi.login({ email, password });
    tokenStore.save(data);
    setUser(data.user);
    return data.user;
  }, []);

  const register = useCallback((payload) => authApi.register(payload), []);

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  const refreshUser = useCallback(async () => {
    const { data } = await authApi.me();
    setUser(data);
    tokenStore.saveUser(data);
    return data;
  }, []);

  const value = useMemo(
    () => ({
      user,
      ready,
      login,
      register,
      logout,
      refreshUser,
      isStaff: user?.role === 'LIBRARIAN' || user?.role === 'ADMIN',
      isAdmin: user?.role === 'ADMIN',
      isStudent: user?.role === 'STUDENT',
    }),
    [user, ready, login, register, logout, refreshUser],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside AuthProvider');
  return context;
}
