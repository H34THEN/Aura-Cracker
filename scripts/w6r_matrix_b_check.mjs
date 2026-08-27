import { createRequire } from "module";
import { join, dirname } from "path";
import { fileURLToPath } from "url";

const require = createRequire(join(dirname(fileURLToPath(import.meta.url)), "../frontend/package.json"));
const { chromium } = require("playwright");

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage();
await page.goto("http://127.0.0.1:5173", { waitUntil: "networkidle" });
await page.getByRole("button", { name: "Habits", exact: true }).click();
await page.waitForTimeout(4000);
const body = await page.locator("body").innerText();
const hasHabit = body.includes("QA — Hydrate Reactor Core") || body.includes("Hydrate Reactor Core");
const hasComplete = /complete|logged|done|1\s*\/\s*1/i.test(body);
console.log(JSON.stringify({ hasHabit, hasComplete, snippet: body.slice(0, 500) }, null, 2));
await browser.close();
