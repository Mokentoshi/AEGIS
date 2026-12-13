import { test, expect } from "@playwright/test";
test("Keycloak PKCE callback opens mapped profile", async ({ page }) => {
  await page.goto("/");
  await page.getByText("Continue with Keycloak").click();
  await page.locator("#username").fill("analyst");
  await page.locator("#password").fill(process.env.DEMO_PASSWORD!);
  await page.locator("#kc-login").click();
  await expect(
    page.getByRole("button", { name: /agent-4 financial analyst/i }),
  ).toBeVisible({ timeout: 15000 });
  await expect(page.getByRole("button", { name: "New transfer" })).toHaveCount(
    0,
  );
});
