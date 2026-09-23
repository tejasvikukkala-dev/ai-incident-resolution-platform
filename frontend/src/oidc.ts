import { UserManager, WebStorageStateStore, InMemoryWebStorage } from "oidc-client-ts";
export const oidcEnabled = import.meta.env.VITE_AUTH_MODE === "oidc";
let manager: UserManager | undefined;
export function oidcManager() {
  if (!oidcEnabled) throw new Error("OIDC is not configured");
  if (!manager) {
    const authority = import.meta.env.VITE_OIDC_AUTHORITY;
    const client_id = import.meta.env.VITE_OIDC_CLIENT_ID;
    if (!authority || !client_id || !authority.startsWith("https://")) throw new Error("Configure HTTPS OIDC authority and public client ID");
    manager = new UserManager({
      authority, client_id, response_type: "code", scope: import.meta.env.VITE_OIDC_SCOPE || "openid profile",
      redirect_uri: `${window.location.origin}/auth/callback`,
      post_logout_redirect_uri: window.location.origin,
      automaticSilentRenew: false, loadUserInfo: false,
      // Only transient PKCE/state survives the login redirect. Access/refresh tokens stay in memory.
      userStore: new WebStorageStateStore({ store: new InMemoryWebStorage() }),
      stateStore: new WebStorageStateStore({ store: window.sessionStorage }),
    });
  }
  return manager;
}
