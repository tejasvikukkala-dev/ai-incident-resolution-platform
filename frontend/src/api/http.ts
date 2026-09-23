import axios from "axios";
import type { Session } from "./types";
const transport = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "/api/v1",
  withCredentials: true,
  timeout: 260000,
});
let authorization: string | undefined;
let generation = 0;
let queue: Promise<unknown> = Promise.resolve();
// Basic authentication rotates the server CSRF token. Keep token acquisition and mutation
// atomic relative to other authenticated requests; credentials exist only in memory.
export function request<T>(
  method: string,
  url: string,
  data?: unknown,
  params?: Record<string, unknown>,
): Promise<T> {
  const epoch = generation;
  const task = queue
    .catch(() => undefined)
    .then(async () => {
      if (epoch !== generation) throw new Error("Session changed");
      const headers: Record<string, string> = {};
      if (authorization) headers.Authorization = authorization;
      if (method !== "GET" && !authorization?.startsWith("Bearer ")) {
        const csrf = await transport.get("/csrf", { headers });
        headers["X-CSRF-TOKEN"] = csrf.data.token;
      }
      const response = await transport.request<T>({
        method,
        url,
        data,
        params,
        headers,
      });
      if (epoch !== generation) throw new Error("Session changed");
      return response.data;
    });
  queue = task;
  return task;
}
export async function login(username: string, password: string) {
  generation++;
  authorization =
    "Basic " +
    btoa(
      String.fromCharCode(
        ...new TextEncoder().encode(username + ":" + password),
      ),
    );
  try {
    return await request<Session>("GET", "/operations/session");
  } catch (e) {
    authorization = undefined;
    throw e;
  }
}
export async function loginBearer(token: string) {
  generation++;
  authorization = "Bearer " + token;
  try { return await request<Session>("GET", "/operations/session"); }
  catch (error) { authorization = undefined; throw error; }
}
export function logout() {
  generation++;
  authorization = undefined;
}
export function errorMessage(error: unknown) {
  if (axios.isAxiosError(error))
    return (
      error.response?.data?.detail ||
      (error.code === "ECONNABORTED"
        ? "Request timed out. Check the job state before retrying."
        : "Unable to reach the API. Check authentication and backend health.")
    );
  return error instanceof Error
    ? error.message
    : "An unexpected error occurred";
}
