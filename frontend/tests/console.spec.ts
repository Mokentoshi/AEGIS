import { test, expect } from "@playwright/test";
test("login, review, approve, reverse and inspect operations", async ({
  page,
}) => {
  page.setDefaultTimeout(7500);
  const errors: string[] = [];
  page.on("pageerror", (err) => {
    errors.push(err.message);
    console.error(err.message);
  });
  const button = (name: string) =>
    page.getByRole("button", { name, exact: true }).first();
  const capture = async (name: string) => {
    await page.waitForTimeout(1000);
    await page.screenshot({ path: "../docs/media/" + name + ".png" });
  };
  await page.goto("/");
  await page.getByLabel("Username").fill("admin");
  await page.getByLabel("Password").fill(process.env.DEMO_PASSWORD!);
  await button("Sign in").click();
  await expect(page.getByText("Transaction activity")).toBeVisible();
  await expect(
    page.locator("svg").filter({ hasText: "k" }).first(),
  ).toBeVisible({ timeout: 15000 });
  await capture("dashboard");
  await button("New transfer").click();
  await page.locator("select[name=src]").selectOption("AC-1021");
  await page.locator("select[name=dst]").selectOption("AC-1022");
  await page.getByLabel("Amount", { exact: true }).fill(
    "2" +
      String(Date.now() % 45000)
        .padStart(6, "0")
        .slice(0, 4) +
      "." +
      String(Date.now() % 99).padStart(2, "0"),
  );
  await capture("transfer");
  await button("Submit transfer").click();
  const dialog = page.getByRole("dialog");
  await expect(dialog.getByText("under review", { exact: true })).toBeVisible();
  await capture("review");
  await button("approve").click();
  await expect(dialog).toHaveCount(0);
  await button("Transactions").click();
  await page.locator("tbody tr").first().click();
  await expect(dialog.getByText("completed", { exact: true })).toBeVisible();
  await capture("completed");
  await button("reverse").click();
  await expect(dialog).toHaveCount(0);
  await expect(page.locator("tbody tr").first()).toContainText("reversed");
  for (const name of [
    "Accounts",
    "Risk Intelligence",
    "Fraud Investigation",
    "Live Operations",
    "Analytics & Reports",
    "Audit Logs",
    "Infrastructure",
    "Administration",
  ]) {
    await button(name).click();
    await expect(page.locator("main section").first()).toBeVisible();
    if (name === "Risk Intelligence") await capture("risk");
    if (name === "Analytics & Reports") {
      for (const [label, suffix] of [
        ["Summary PDF", ".pdf"],
        ["Payments CSV", ".csv"],
      ]) {
        const download = page.waitForEvent("download", { timeout: 15000 });
        await button(label).click();
        const file = await download;
        expect(file.suggestedFilename()).toContain(suffix);
        expect(await file.failure()).toBeNull();
      }
    }
    if (name === "Audit Logs") {
      await button("Verify integrity").click();
      await expect(page.getByRole("status")).toContainText(
        "0 ledger discrepancies",
      );
    }
  }
  await expect(page.getByRole("status")).toHaveCount(0);
  await button("Theme").click();
  await button("Dashboard").click();
  await capture("light");
  await page.setViewportSize({ width: 390, height: 840 });
  await capture("mobile");
  expect(
    await page.evaluate(() => document.documentElement.scrollWidth),
  ).toBeLessThanOrEqual(390);
  expect(errors).toEqual([]);
});
