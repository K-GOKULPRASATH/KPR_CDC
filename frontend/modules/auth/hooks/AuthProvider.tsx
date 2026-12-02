"use client";

import {
  createContext,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { usePathname, useRouter } from "next/navigation";
import {
  clearAccessToken,
  setUnauthorizedHandler,
} from "@/lib/apiClient";
import { isGuestAuthPath, isProtectedPath } from "@/lib/auth/routeConfig";
import { authService } from "@/modules/auth/services/authService";
import {
  ApiError,
  type LoginRequest,
  type RegisterRequest,
  type SessionAuthResponse,
  type UserResponse,
} from "@/modules/auth/types/auth.types";

export interface AuthContextValue {
  user: UserResponse | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  sessionError: string | null;
  login: (payload: LoginRequest) => Promise<SessionAuthResponse>;
  register: (payload: RegisterRequest) => Promise<SessionAuthResponse>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<UserResponse | null>;
  retrySession: () => Promise<void>;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

interface AuthProviderProps {
  children: ReactNode;
}

function getCurrentPath(fallbackPathname: string): string {
  if (typeof window !== "undefined") {
    return `${window.location.pathname}${window.location.search}`;
  }
  return fallbackPathname;
}

function buildLoginRedirectUrl(activePathname: string): string {
  if (!isProtectedPath(activePathname)) {
    return "/login";
  }
  const currentPath = getCurrentPath(activePathname);
  return `/login?redirect=${encodeURIComponent(currentPath)}`;
}

function formatSessionErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 0) {
      return "Unable to reach the authentication service. Please check your connection and try again.";
    }
    if (error.status >= 500) {
      return "Authentication service is temporarily unavailable. Please try again shortly.";
    }
    return error.detail;
  }
  return "Unable to verify your session right now. Please try again.";
}

/**
 * Client-side authentication state provider hydrating the in-memory access token
 * from the HttpOnly refresh cookie on mount and coordinating session lifecycle.
 */
export function AuthProvider({ children }: AuthProviderProps) {
  const router = useRouter();
  const pathname = usePathname();
  const [user, setUser] = useState<UserResponse | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [sessionError, setSessionError] = useState<string | null>(null);
  const sessionGenerationRef = useRef(0);
  const isMountedRef = useRef(true);
  const pathnameRef = useRef(pathname);

  useEffect(() => {
    pathnameRef.current = pathname;
  }, [pathname]);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      sessionGenerationRef.current += 1;
      clearAccessToken();
      setUser(null);
      setSessionError(null);
      setIsLoading(false);

      const activePathname =
        typeof window !== "undefined"
          ? window.location.pathname
          : pathnameRef.current;

      if (!isGuestAuthPath(activePathname)) {
        router.replace(buildLoginRedirectUrl(activePathname));
      }
    });

    return () => {
      setUnauthorizedHandler(null);
    };
  }, [router]);

  const hydrateSession = useCallback(async (): Promise<void> => {
    const gen = sessionGenerationRef.current;

    try {
      const session = await authService.refreshSession();
      if (!isMountedRef.current || gen !== sessionGenerationRef.current) {
        return;
      }

      if (session) {
        setUser(session.user);
        setSessionError(null);
      } else {
        setUser(null);
        setSessionError(null);
        const activePathname =
          typeof window !== "undefined"
            ? window.location.pathname
            : pathnameRef.current;
        if (isProtectedPath(activePathname)) {
          router.replace(buildLoginRedirectUrl(activePathname));
        }
      }
    } catch (error) {
      if (!isMountedRef.current || gen !== sessionGenerationRef.current) {
        return;
      }

      // Transient upstream/network errors (502/503/network) leave the HttpOnly
      // cookie intact; stay on the page and expose sessionError to avoid a
      // redirect loop with proxy.ts.
      setUser(null);
      setSessionError(formatSessionErrorMessage(error));
    } finally {
      if (isMountedRef.current && gen === sessionGenerationRef.current) {
        setIsLoading(false);
      }
    }
  }, [router]);

  useEffect(() => {
    isMountedRef.current = true;
    void Promise.resolve().then(() => hydrateSession());

    return () => {
      isMountedRef.current = false;
    };
  }, [hydrateSession]);

  const retrySession = useCallback(async (): Promise<void> => {
    sessionGenerationRef.current += 1;
    setIsLoading(true);
    setSessionError(null);
    await hydrateSession();
  }, [hydrateSession]);

  const login = useCallback(
    async (payload: LoginRequest): Promise<SessionAuthResponse> => {
      const session = await authService.login(payload);
      sessionGenerationRef.current += 1;
      setUser(session.user);
      setSessionError(null);
      setIsLoading(false);
      return session;
    },
    []
  );

  const register = useCallback(
    async (payload: RegisterRequest): Promise<SessionAuthResponse> => {
      const session = await authService.register(payload);
      sessionGenerationRef.current += 1;
      setUser(session.user);
      setSessionError(null);
      setIsLoading(false);
      return session;
    },
    []
  );

  const logout = useCallback(async (): Promise<void> => {
    sessionGenerationRef.current += 1;
    try {
      await authService.logout();
    } finally {
      clearAccessToken();
      setUser(null);
      setSessionError(null);
      setIsLoading(false);
      router.replace("/login");
    }
  }, [router]);

  const refreshProfile = useCallback(async (): Promise<UserResponse | null> => {
    try {
      const profile = await authService.getMe();
      setUser(profile);
      setSessionError(null);
      return profile;
    } catch {
      return null;
    }
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isLoading,
      isAuthenticated: user !== null,
      sessionError,
      login,
      register,
      logout,
      refreshProfile,
      retrySession,
    }),
    [
      user,
      isLoading,
      sessionError,
      login,
      register,
      logout,
      refreshProfile,
      retrySession,
    ]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
