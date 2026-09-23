import { oidcEnabled, oidcManager } from "./oidc";
import { createContext, useContext, useState, useEffect, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { login, loginBearer, logout } from "./api/http";
import type { Session } from "./api/types";
const Auth = createContext<{
  session: Session | null;
  signIn: (u: string, p: string) => Promise<void>;
  signOut: () => void;
}>({ session: null, signIn: async () => {}, signOut: () => {} });
let callback: Promise<Session> | undefined;
export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null);
  const client = useQueryClient();
  useEffect(() => {
    if (!oidcEnabled || window.location.pathname !== "/auth/callback") return;
    callback ??= oidcManager().signinRedirectCallback().then(user => {
      window.history.replaceState({}, "", "/");
      if (!user.access_token || user.expired) throw new Error("Access token missing or expired");
      return loginBearer(user.access_token);
    });
    callback.then(setSession).catch(() => { window.history.replaceState({}, "", "/?login=failed"); });
  }, []);
  return (
    <Auth.Provider
      value={{
        session,
        signIn: async (u, p) => {
          if (oidcEnabled) { await oidcManager().signinRedirect(); return; }
          const s = await login(u, p);
          client.clear();
          setSession(s);
        },
        signOut: () => {
          logout();
          client.clear();
          setSession(null);
          if (oidcEnabled) void oidcManager().removeUser();
        },
      }}
    >
      {children}
    </Auth.Provider>
  );
}
export const useAuth = () => useContext(Auth);
export function useCan(...roles: string[]) {
  const { session } = useAuth();
  return roles.some((r) => session?.roles.includes(r));
}
