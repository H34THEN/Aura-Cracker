import { createRequire } from "module";
import { join, dirname } from "path";
import { fileURLToPath } from "url";

const require = createRequire(join(dirname(fileURLToPath(import.meta.url)), "../frontend/package.json"));
const { chromium } = require("playwright");

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage();
const failures = [];
page.on("response", (res) => {
  if (res.url().includes("/api/v1/") && !res.ok()) {
    failures.push({ url: res.url(), status: res.status() });
  }
});
await page.goto("http://127.0.0.1:5173", { waitUntil: "networkidle" });
await page.getByRole("button", { name: "Habits", exact: true }).click();
await page.waitForTimeout(2000);
console.log(JSON.stringify({ failures, body: (await page.locator("body").innerText()).slice(0, 800) }, null, 2));
await browser.close();
