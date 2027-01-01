// 知华科技 · https://www.zhuatech.cn/
export const names = {
  booked: "待到店",
  arrived: "已到店",
  done: "已完成",
  missed: "已爽约",
  cancelled: "已取消",
};
export const pad = (n) => String(n).padStart(2, "0");
export const time = (n) => pad(Math.floor(n / 60)) + ":" + pad(n % 60);
export const range = (r) => time(r.start_min) + " – " + time(r.end_min);
export const add = (d, i) =>
  new Date(Date.parse(d) + 86400000 * i).toISOString().slice(0, 10);
export const weekday = (d) => "周" + "日一二三四五六"[new Date(d).getUTCDay()];
export async function request(path, data) {
  let response;
  try {
    response = await fetch("/api/" + path, {
      signal: AbortSignal.timeout(15000),
      ...(data
        ? {
            method: "POST",
            headers: { "X-Booking": "1", "Content-Type": "application/json" },
            body: JSON.stringify(data),
          }
        : {}),
    });
  } catch {
    throw Error(data ? "提交结果未知，请先查询记录" : "网络异常，请重试");
  }
  const value = await response.json().catch(() => ({}));
  if (!response.ok)
    throw Object.assign(
      Error(
        value.error ||
          (response.status === 429 ? "操作频繁，请稍后重试" : "服务暂时不可用"),
      ),
      { status: response.status },
    );
  return value;
}
