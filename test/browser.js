// 知华科技 · https://www.zhuatech.cn/
import { chromium } from "playwright";
import assert from "node:assert/strict";
import { mkdirSync } from "node:fs";
import { add } from "../frontend/src/common.js";
process.loadEnvFile();
const base = "http://127.0.0.1:" + process.env.WEB_PORT;
const browser = await chromium.launch({
  channel: process.env.CHANNEL || "msedge",
});
const p = await browser.newPage({
  locale: "zh-CN",
  timezoneId: "Asia/Shanghai",
});
const errors = [];
p.on("pageerror", (e) => errors.push(e.message));
p.setDefaultTimeout(5500);
const dir = "review/v3/screens";
mkdirSync(dir, { recursive: true });
const loc = (s) => p.locator(s);
const click = async (s) => loc(s).first().click();
const button = (s) =>
  p.getByRole("button", { name: s, exact: true }).first().click();
const wait = async (s) => loc(s).first().waitFor();
const size = async (
  width,
  height = width === 1440
    ? 900
    : width === 1366
      ? 768
      : width === 360
        ? 800
        : 844,
) => p.setViewportSize({ width, height });
async function shot(name) {
  await p.mouse.move(1, 1);
  await p.evaluate(() => document.fonts.ready);
  await p.screenshot({ path: dir + "/" + name + ".png", fullPage: false });
  const delta = await p.evaluate(
    () => document.documentElement.scrollWidth - innerWidth,
  );
  assert(delta <= 1, name + " overflow " + delta);
}
const widths = [1440, 1366, 721, 720, 421, 420, 390, 360, 320];
const today = (await (await p.request.get(base + "/api/catalog")).json()).today;
async function menu(k) {
  if (p.viewportSize().width <= 720) await button("导航菜单");
  await click('[data-menu="' + k + '"]');
}
try {
  await size(1440);
  await p.goto(base + "/admin.html");
  await wait(".signin input");
  await shot("login");
  await loc(".signin input").first().fill("admin");
  await loc("[type=password]").fill(process.env.ADMIN_PASSWORD);
  await button("登录");
  await wait(".week");
  await click(".week button:nth-child(2)");
  await wait(".pager");
  for (const w of widths) {
    await size(w);
    await loc(".page-heading h1").click();
    await shot("calendar-" + w);
    await click(".inspect:visible");
    await wait(".record-drawer[open]");
    assert((await loc(".record-drawer").innerText()).includes("夏桐"));
    await shot("detail-" + w);
    await p.keyboard.press("Escape");
    await loc(".record-drawer").waitFor({ state: "hidden" });
    console.log(w, "日历、详情、Esc、页面宽度通过");
  }
  await size(1366);
  await button("下一页");
  await p.getByText("2 / 2", { exact: false }).first().waitFor();
  await loc("[aria-label=关键词]").fill("夏桐");
  await loc("[aria-label=关键词]").press("Enter");
  await p.getByText("共 1 条", { exact: false }).first().waitFor();
  await shot("filtered");
  await button("重置");
  await button("今天");
  await loc(".desktop-record-table").getByText("秦女士").first().waitFor();
  await loc(".desktop-record-table tr")
    .filter({ hasText: "秦女士" })
    .locator(".inspect")
    .click();
  await button("到店核验");
  await loc("dialog[open] input").fill("000000");
  await button("确认到店核验");
  await wait("dialog[open] [role=alert]");
  await shot("verify");
  assert.equal(await loc("dialog[open] input").inputValue(), "000000");
  await p.keyboard.press("Escape");
  await p.keyboard.press("Escape");
  await p.route(
    "**/api/calendar?*",
    (r) => r.fulfill({ status: 503, json: { error: "暂时无法读取预约" } }),
    { times: 1 },
  );
  await button("刷新");
  await wait("[role=alert]");
  await shot("retry");
  await button("重试");
  await wait(".week");
  await menu("site");
  await wait(".settings");
  await shot("schedule");
  await button("排班");
  await wait("dialog[open]");
  await shot("shift");
  await size(360);
  await shot("shift-mobile");
  await button("取消");
  await button("编辑服务");
  await wait("dialog[open]");
  await shot("duration");
  await button("保存");
  await p.getByText("已保存", { exact: true }).waitFor();
  await wait(".settings");
  await size(1366);
  await menu("accounts");
  await wait(".pager");
  await shot("accounts");
  await button("新增员工");
  await wait("dialog[open]");
  await shot("staff-edit");
  await button("取消");
  for (const k of ["roles", "orgs", "menus", "audit"]) {
    await menu(k);
    await wait(".pager");
    await shot(k);
  }
  await size(390);
  await button("导航菜单");
  await shot("nav");
  await click("[data-menu=site]");
  await wait(".settings");
  await shot("settings-mobile");
  await button("退出");
  await wait(".signin");
  await p.goto(base + "/");
  await wait(".week");
  await loc("input[type=date]").fill(add(today, 6));
  await loc(".choices select").nth(2).selectOption("2");
  await wait(".slots button:enabled");
  for (const w of widths) {
    await size(w);
    await loc(".date-head h2").first().click();
    await shot("booking-" + w);
  }
  await size(390);
  await click(".slots button:enabled");
  await wait(".order");
  await shot("order");
  await loc(".contact input").first().fill("蓝女士");
  await loc("[type=tel]").fill("13800000000");
  await button("确认预约");
  await wait(".voucher");
  await shot("receipt");
  await p.reload();
  await button("我的预约");
  await wait(".voucher");
  await button("改期");
  await wait(".original");
  await loc("input[type=date]").fill(add(today, 7));
  await wait(".slots button:enabled");
  await click(".slots button:nth-child(2)");
  await shot("move");
  await button("确认改期");
  await wait(".voucher");
  assert((await loc(".receipt").innerText()).includes(add(today, 7)));
  await button("取消预约");
  await wait("dialog[open]");
  await shot("cancel");
  await button("确认取消");
  await p.getByText("已取消", { exact: true }).first().waitFor();
  await shot("cancelled");
  await button("到店预约");
  await loc(".choices select").first().selectOption("B");
  await wait(".slots button:enabled");
  await shot("store-b");
  assert.deepEqual(errors, []);
  console.log(
    "通过：分页、查询、核验失败保留、重试、排班、服务保存、权限目录、退出、预约、刷新查询、改期、取消、切店；无脚本异常",
  );
} catch (e) {
  await p.screenshot({ path: dir + "/failure.png" });
  console.log(errors);
  throw e;
} finally {
  await browser.close();
}
