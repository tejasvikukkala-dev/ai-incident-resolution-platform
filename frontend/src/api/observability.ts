import { request } from "./http";
import type { Json } from "./types";
export const observabilityApi = {
  context: (id: string) =>
    request<Json>("GET", `/incidents/${id}/operational-context`),
  deployments: () => request<Json[]>("GET", "/deployments"),
  dependencies: (id: string) =>
    request<Json[]>("GET", `/services/${id}/dependencies`),
};
