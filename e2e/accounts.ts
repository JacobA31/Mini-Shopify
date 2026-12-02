import { expect, type Page } from "@playwright/test";

// The demo accounts the app seeds on startup (config/DemoDataSeeder, listed in the README).
// Several tests can log in as the same account at once: each browser context has its own session.
export type Account = { username: string; password: string };

export const DEMO_MERCHANT: Account = { username: "demo-merchant", password: "merchant123" };
export const DEMO_CUSTOMER: Account = { username: "demo-customer", password: "customer123" };

/** Fills in and submits the login form, on a page that is already showing it. */
export async function submitLogin(page: Page, account: Account): Promise<void> {
    await page.getByLabel("Username").fill(account.username);
    await page.getByLabel("Password").fill(account.password);
    await page.getByRole("button", { name: "Log in" }).click();
    await expect(page.getByRole("button", { name: "Log out" })).toBeVisible();
}

/** Opens the login page and logs in. */
export async function logIn(page: Page, account: Account): Promise<void> {
    await page.goto("/login");
    await submitLogin(page, account);
}

export async function logOut(page: Page): Promise<void> {
    await page.getByRole("button", { name: "Log out" }).click();
    await expect(page.getByText("You have been logged out.")).toBeVisible();
}
