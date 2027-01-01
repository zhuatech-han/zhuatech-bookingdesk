// 知华科技 · https://www.zhuatech.cn/
import { request } from "playwright";
import { strict as assert } from "node:assert";
import { add } from "../frontend/src/common.js";
process.loadEnvFile();
async function read(port) {
  const http = await request.newContext({
    baseURL: "http://127.0.0.1:" + port + "/api/",
    extraHTTPHeaders: { "X-Booking": "1" },
  });
  const login = await http.post("login", {
    data: { login: "admin", password: process.env.ADMIN_PASSWORD },
  });
  assert.equal(login.status(), 200);
  async function get(path) {
    const r = await http.get(path);
    assert.equal(r.status(), 200);
    return r.json();
  }
  const data = [await get("catalog"), await get("directory")];
  for (let i = -1; i <= 9; i++) {
    const day = add(data[0].today, i);
    for (const store of ["A", "B"]) {
      if (i >= 0)
        data.push(await get("settings?store=" + store + "&day=" + day));
      for (let page = 1; ; page++) {
        const entries = await get(
          "calendar?store=" + store + "&day=" + day + "&page=" + page,
        );
        data.push(entries);
        if (page * 10 >= entries.total) break;
      }
    }
  }
  await http.dispose();
  return JSON.stringify(data, (_, v) =>
    v && typeof v === "object" && !Array.isArray(v)
      ? Object.fromEntries(
          Object.keys(v)
            .sort()
            .map((k) => [k, v[k]]),
        )
      : v,
  );
}
assert(
  (await read(process.env.WEB_PORT)) === (await read(process.env.RESTORE_PORT)),
  "恢复比对未通过",
);
console.log("管理员登录、目录、两店排班与十一天预约逐页一致");
