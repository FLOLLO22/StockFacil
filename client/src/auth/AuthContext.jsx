import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, refreshSession, request, setAccessToken, setSessionExpiredHandler } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(false);

  const applySession = useCallback((session) => {
    setAccessToken(session.accessToken);
    setUser(session.user);
  }, []);

  useEffect(() => {
    setSessionExpiredHandler(() => setUser(null));
    // Al recargar la página, se intenta recuperar la sesión con la cookie de refresh.
    refreshSession()
      .then((s) => setUser(s.user))
      .catch(() => setUser(null))
      .finally(() => setReady(true));
  }, []);

  const login = useCallback(async (email, password) => {
    applySession(await request('/auth/login', { method: 'POST', body: { email, password } }));
  }, [applySession]);

  const register = useCallback(async (data) => {
    applySession(await request('/auth/register', { method: 'POST', body: data }));
  }, [applySession]);

  const logout = useCallback(async () => {
    try {
      await api.post('/auth/logout');
    } finally {
      setAccessToken(null);
      setUser(null);
    }
  }, []);

  const updateUser = useCallback((changes) => setUser((u) => ({ ...u, ...changes })), []);

  const value = useMemo(() => ({
    user, ready, login, register, logout, updateUser, isAdmin: user?.role === 'ADMIN',
  }), [user, ready, login, register, logout, updateUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
