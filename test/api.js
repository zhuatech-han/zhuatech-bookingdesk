// 知华科技 · https://www.zhuatech.cn/ · 仅用于隔离空库
import { request } from "playwright";
import { strict as assert } from "node:assert";
import { randomUUID } from "node:crypto";
import { add } from "../frontend/src/common.js";
import { execFileSync } from "node:child_process";
assert(
  /^bd19[a-z0-9_-]*$/.test(process.env.COMPOSE_PROJECT_NAME),
  "独立空库测试需要 bd19 前缀",
);
process.loadEnvFile();
const baseURL = "http://127.0.0.1:" + process.env.WEB_PORT + "/api/";
let count = 0;
async function client() {
  const c = await request.newContext({
    baseURL,
    extraHTTPHeaders: { "X-Booking": "1" },
  });
  return async (path, data, status = 200) => {
    const res = await c.fetch(path, { method: data ? "POST" : "GET", data });
    const body = await res.json().catch(() => ({}));
    count++;
    const actual = res.status();
    assert(
      [status].flat().includes(actual),
      path +
        " expected " +
        status +
        " got " +
        actual +
        " " +
        (body.error || ""),
    );
    return Array.isArray(status) ? actual : body;
  };
}
const admin = await client(),
  a = await client(),
  b = await client(),
  merchant = await client();
const { today } = await a("catalog");
await b("catalog");
await a("calendar?store=A&day=" + today, null, 401);
await admin("login", { login: "admin", password: process.env.ADMIN_PASSWORD });
const pass = randomUUID();
const account = {
  kind: "accounts",
  key: "front",
  title: "滨江前台",
  desk: "A",
  enabled: true,
  org: 1,
  role: 2,
  password: pass,
};
await admin("directory", account);
await merchant("login", { login: "front", password: pass });
await merchant("settings?store=A&day=" + today, null, 403);
await merchant("calendar?store=B&day=" + today, null, 403);
await merchant("directory", account, 403);
await merchant("calendar?store=A&day=" + today);
await admin("directory", { ...account, existing: true, enabled: false });
await merchant("calendar?store=A&day=" + today, null, 401);
console.log("权限、跨店、员工停用通过");
const day = add(today, 2),
  path = "customer/change";
const book = (start = 540, staff = 1, service = 1) => ({
  version: 0,
  id: randomUUID(),
  store: "A",
  day,
  start,
  staff,
  service,
  action: "book",
  minutes: [0, 30, 90, 45][service],
  customer: "林女士",
  phone: "13800000000",
});
const first = book(540, 1, 2);
await a(path, first);
await a(path, first, 409);
await b(path, book(615), 409);
await b(path, book(660, 1, 2), 409);
await b(path, book(1065), 409);
await b(path, book(631), 400);
await b(path, book(945, 3), 404);
await b(path, { ...book(), day: add(today, 30) }, 400);
const second = book(630);
await b(path, second);
const move = { ...first, action: "move", version: 1, start: 585 };
await b(path, move, 404);
await a(path, move, 409);
const [old] = await a("mine");
assert.equal(old.start_min, 540);
assert.equal(old.version, 1);
await a(path, { ...move, start: 780 });
await a(path, { ...move, action: "cancel" }, 409);
await a(path, { ...move, action: "cancel", version: 2 });
await b(path, book(780, 1, 2));
console.log(
  "跨时段、午休、相邻边界、越权、改期失败原约不变、改期后版本、取消释放通过",
);
const settings = "settings?store=A&day=" + day;
const { store } = await admin(settings);
const cfg = {
  minutes: 0,
  capacity: 0,
  active: 1,
  store: "A",
  revision: store.revision,
  id: 1,
  kind: "shift",
  day,
  shift: { start: 540, pause: 720, resume: 780, end: 1080, capacity: 0 },
};
await admin("settings", cfg, 409);
await admin("settings", { ...cfg, day: add(day, 1) });
await admin("settings", { ...cfg, day: add(day, 1) }, 409);
assert(
  !(await b("slots?store=A&staff=1&service=1&day=" + add(day, 1))).some(
    (x) => x.left,
  ),
);
await admin("settings", {
  capacity: 0,
  store: "A",
  kind: "service",
  id: 2,
  title: "个人写真",
  minutes: 75,
  active: 1,
  revision: store.revision + 1,
});
assert.equal((await a("mine"))[0].end_min, 870);
await admin("settings", {
  capacity: 0,
  store: "A",
  kind: "service",
  id: 2,
  title: "个人写真",
  minutes: 90,
  active: 1,
  revision: store.revision + 2,
});
console.log("排班冲突、全天休息、陈旧版本、时长快照通过");
const clients = await Promise.all(Array.from({ length: 8 }, () => client()));
await Promise.all(clients.map((c) => c("catalog")));
for (const staff of [1, 2]) {
  await new Promise((r) => setTimeout(r, 1700));
  const results = await Promise.all(
    clients.map((c) =>
      c(path, book(staff === 1 ? 900 : 960, staff), [200, 409]),
    ),
  );
  assert.equal(results.filter((v) => v === 200).length, staff);
  console.log("8 个独立会话争抢容量", staff, "成功", staff, "冲突", 8 - staff);
}
await new Promise((r) => setTimeout(r, 1200));
const concurrent = { ...book(540), day: add(today, 9) };
await a(path, concurrent);
const races = await Promise.all(
  [600, 660].map((start) =>
    a(path, { ...concurrent, version: 1, action: "move", start }, [200, 409]),
  ),
);
assert.deepEqual(races.sort(), [200, 409]);
const updated = (await a("mine")).find((r) => r.id === concurrent.id);
assert.equal(updated.version, 2);
assert([600, 660].includes(updated.start_min));
console.log("同单并发改期只有一个版本生效");
const names = [
  "夏桐",
  "周可",
  "陈先生",
  "许静",
  "江女士",
  "林晨",
  "宋言",
  "陆妍",
  "季宁",
  "吴女士",
  "蒋齐",
  "黎晓",
];
for (let i = 0; i < 12; i++) {
  const c = clients[i % 8];
  const q = {
    ...book(
      [540, 555, 585, 600, 630, 660, 780, 810, 870, 900, 945, 990][i],
      (i % 2) + 1,
      i === 6 ? 2 : 1,
    ),
    day: add(today, 1),
    customer: names[i],
  };
  await c(path, q);
  if (i === 2) await c(path, { ...q, action: "cancel", version: 1 });
}
const entries = await admin("calendar?store=A&day=" + add(today, 1));
assert.equal(entries.total, 12);
assert.equal(entries.rows.length, 10);
assert(!("pin" in entries.rows[0]));
assert.equal(
  (await admin("calendar?store=A&day=" + add(today, 1) + "&page=2")).rows
    .length,
  2,
);
console.log("日历服务端分页、核验码字段隔离通过");
// 仅在明确指定的测试项目中模拟时间经过，不改变主机时钟。
const seed = async (start, who, name, offset) => {
  const q = { ...book(start, 2), day: add(today, 5), customer: name };
  await who(path, q);
  const cmd =
    "update bd_booking set workday='" +
    add(today, offset) +
    "' where id='" +
    q.id +
    "';";
  assert(/^bd19[a-z0-9_-]*$/.test(process.env.COMPOSE_PROJECT_NAME));
  execFileSync(
    "docker",
    [
      "compose",
      "exec",
      "-T",
      "mysql",
      "sh",
      "-ec",
      'MYSQL_PWD="$MYSQL_PASSWORD" mysql -ubookingdesk zhuatech_bookingdesk',
    ],
    { input: cmd },
  );
  return {
    ...q,
    version: 1,
    pin: (await who("mine")).find((r) => r.id === q.id).pin,
  };
};
const r = await seed(540, a, "沈宁", 0);
await admin("process", { ...r, action: "finish" }, 409);
await admin("process", { ...r, action: "arrive", pin: "000000" }, 409);
await admin("process", { ...r, action: "arrive" });
await admin("process", { ...r, action: "arrive" }, 409);
await admin("process", { ...r, action: "finish", version: 2 });
const missed = await seed(600, b, "杜安", -1);
await admin("process", { ...missed, action: "miss" });
await admin("process", { ...second, version: 1, action: "miss" }, 409);
await seed(780, b, "秦女士", 0);
assert.equal(
  (await admin("directory/page?kind=audit&keyword=finish")).total,
  1,
);
console.log(
  "模拟到期、核验码错误、重复到店、完成、爽约、审计通过。接口断言",
  count,
);
