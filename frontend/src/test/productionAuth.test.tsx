import { describe, it, expect, vi, afterEach } from "vitest";
import { render, screen, cleanup } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
const signIn = vi.hoisted(() => vi.fn().mockResolvedValue(undefined));
vi.mock("../auth", () => ({ useAuth: () => ({ signIn }) }));
vi.mock("../oidc", () => ({ oidcEnabled: true }));
import Login from "../pages/Login";
afterEach(() => { cleanup(); vi.clearAllMocks(); });
describe("Enterprise login", () => {
  it("uses enterprise sign-in without collecting a password", () => {
    render(<Login />);
    expect(screen.getByRole("button", { name: "Enterprise sign in" })).toBeInTheDocument();
    expect(screen.queryByLabelText("Password")).not.toBeInTheDocument();
  });
  it("starts the configured identity-provider flow", async () => {
    render(<Login />);
    await userEvent.click(screen.getByRole("button", { name: "Enterprise sign in" }));
    expect(signIn).toHaveBeenCalledOnce();
  });
});
