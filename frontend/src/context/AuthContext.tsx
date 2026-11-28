import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authApi, decodeJwt, isJwtExpired, userApi } from '../api/client';
import type { RegisterPayload, UserProfile } from '../types';

const TOKEN_STORAGE_KEY = 'urbanglide_jwt_token';
const PROFILE_STORAGE_KEY = 'urbanglide_user_profile';

interface AuthContextValue {
  token: string | null;
  profile: UserProfile | null;
  loading: boolean;
  login: (email: string, password: string, expectedRole?: 'PASSENGER' | 'DRIVER') => Promise<UserProfile>;
  register: (payload: RegisterPayload) => Promise<UserProfile>;
  refreshProfile: () => Promise<UserProfile | null>;
  setProfile: React.Dispatch<React.SetStateAction<UserProfile | null>>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [token, setToken] = useState<string | null>(() => {
    const stored = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (!stored || isJwtExpired(stored)) {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      localStorage.removeItem(PROFILE_STORAGE_KEY);
      return null;
    }
    return stored;
  });

  const [profile, setProfile] = useState<UserProfile | null>(() => {
    try {
      const raw = localStorage.getItem(PROFILE_STORAGE_KEY);
      return raw ? (JSON.parse(raw) as UserProfile) : null;
    } catch {
      return null;
    }
  });

  const [loading, setLoading] = useState<boolean>(Boolean(token));

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(PROFILE_STORAGE_KEY);
    setToken(null);
    setProfile(null);
  }, []);

  const refreshProfile = useCallback(async () => {
    const activeToken = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (!activeToken || isJwtExpired(activeToken)) {
      logout();
      return null;
    }
    const fetched = await userApi.getMyProfile(activeToken);
    localStorage.setItem(PROFILE_STORAGE_KEY, JSON.stringify(fetched));
    setProfile(fetched);
    return fetched;
  }, [logout]);

  useEffect(() => {
    let active = true;
    async function syncSession() {
      if (!token) {
        setLoading(false);
        return;
      }
      try {
        const fetched = await userApi.getMyProfile(token);
        if (active) {
          localStorage.setItem(PROFILE_STORAGE_KEY, JSON.stringify(fetched));
          setProfile(fetched);
        }
      } catch {
        if (active) {
          logout();
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }
    syncSession();
    return () => {
      active = false;
    };
  }, [token, logout]);

  const login = useCallback(
    async (email: string, password: string, expectedRole?: 'PASSENGER' | 'DRIVER') => {
      const loginRes = await authApi.login(email, password);
      const decoded = decodeJwt(loginRes.token);
      const actualRole = (loginRes.role || decoded?.role || '').toUpperCase();

      if (expectedRole && actualRole !== expectedRole) {
        const label = expectedRole === 'DRIVER' ? 'Driver / Captain' : 'Passenger / User';
        throw new Error(
          `This account is registered as ${actualRole}. Please switch to the ${actualRole === 'DRIVER' ? 'Driver' : 'User (Passenger)'} login tab (not ${label}).`
        );
      }

      localStorage.setItem(TOKEN_STORAGE_KEY, loginRes.token);
      setToken(loginRes.token);

      const fetchedProfile = await userApi.getMyProfile(loginRes.token);
      localStorage.setItem(PROFILE_STORAGE_KEY, JSON.stringify(fetchedProfile));
      setProfile(fetchedProfile);
      return fetchedProfile;
    },
    []
  );

  const register = useCallback(async (payload: RegisterPayload) => {
    await authApi.register(payload);
    const loginRes = await authApi.login(payload.email, payload.password);
    localStorage.setItem(TOKEN_STORAGE_KEY, loginRes.token);
    setToken(loginRes.token);

    const fetchedProfile = await userApi.getMyProfile(loginRes.token);
    localStorage.setItem(PROFILE_STORAGE_KEY, JSON.stringify(fetchedProfile));
    setProfile(fetchedProfile);
    return fetchedProfile;
  }, []);

  return (
    <AuthContext.Provider
      value={{
        token,
        profile,
        loading,
        login,
        register,
        refreshProfile,
        setProfile,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
