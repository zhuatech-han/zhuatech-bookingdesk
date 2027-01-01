# BookingDesk 1.0.0 部署与操作手册

[返回首页](../README.md) · [许可](../LICENSE) · [知华科技](https://www.zhuatech.cn/)

## 1　首次部署

使用 Docker Compose v2、Node.js 24 和可访问 Docker Hub、Maven Central、npm 的构建环境。以下命令从解压后的工程根目录执行。若下载的是发行包，先在 ZIP 所在目录用 `shasum -a 256 -c SHA256SUMS` 核验。

```sh
node scripts/init-env.js
docker compose up -d --build --wait
docker compose ps
curl -fsS http://127.0.0.1:4349/api/health
```

初次建库自动应用两次 Flyway 迁移。浏览器进入 [到店预约](http://127.0.0.1:4349/) 或 [商户登录](http://127.0.0.1:4349/admin.html)。初始账号为 admin，密码见本机私有 .env 中的 ADMIN_PASSWORD。生成脚本不会覆盖文件。先用员工账号页编辑管理员更换口令，再重新登录。修改环境变量不会重置已有账号。常用维护命令为 `docker compose logs --tail=100 backend`、`docker compose stop` 和 `docker compose up -d --wait`。保留项目名和数据卷。

默认仅监听本机。端口冲突时首次运行改用 `WEB_PORT=4350 node scripts/init-env.js`。对外部署需另行取得授权，通过同源 HTTPS 反向代理到本机，设置 COOKIE_SECURE=true 并重建容器。前端生成预约号需要 HTTPS 或 localhost 等安全上下文。不要直接暴露数据库。代理后本机 Nginx 可能把访问者视为同一来源，应由运维在可信入口规划限流。环境文件、顾客联系方式、备份和审计均需限制访问。上线前确定隐私告知、数据保留期限和定期备份方案。

## 2　店长开店

1. 在「服务与排班」选择 A 或 B，修改店名。初始示例是两个摄影工作室，门店代码固定。先停用暂不接单的人员和项目，再录入实际服务。员工登录账号和顾客选择的服务人员分开维护。
2. 新增人员，设置默认同时接待数 1–12。每人可承接本门店所有启用项目。项目时长为 15–240 分钟，按 15 分钟递增。修改时长不改变已预约订单的时长。停用后不接受新约，已约订单保留，可继续办理或取消。
3. 默认每天 09:00–18:00，12:00–13:00 休息。选择日期，点击人员旁「排班」设置当日上下班、一次休息和容量。时间为北京时间，按 15 分钟对齐。休息起止相同表示不休息，容量 0 表示全天休息。当日设置覆盖默认容量。系统拒绝会影响已有占用的缩班或降容。先与顾客沟通改期或取消，再重新保存。
4. 管理员在「部门管理」「角色权限」「员工账号」中分配职责。员工密码不少于 12 个字符且不超过 72 个 UTF-8 字节。前台仅办理所属门店，排班主管还可维护该店配置。审计权限可查全店日志，仅分配给受信任人员。员工、角色、部门、菜单管理仅限 admin。菜单隐藏只改变导航，撤权应编辑角色或停用账号。

## 3　顾客预约

选门店、人员和服务，点日期或日期输入框，选择显示有余量的起始时间。每单占一个接待名额。系统按整段服务中最少的剩余名额显示可约量。例如 90 分钟服务可从 10:30 到 12:00，10:45 开始将跨越午休，页面不会提供该选项。填姓名和大陆手机号，确认后保存到店核验码。

「我的预约」按本浏览器访客 Cookie 识别，默认保留 90 天。清除 Cookie、过期或换设备后无法自助找回。勿共用浏览器。开始前可在原店、原项目下更换日期、时段和在岗人员，或点取消并二次确认。新时段不足时原预约仍有效。若项目已停用，请联系门店。提交超时先查「我的预约」，再决定是否重试。手机号不用于登录，不发送短信。

## 4　前台办理

「预约日历」选店和日期，七日栏显示从所选日期起的全部订单数，含取消记录。列表支持按单号前缀、顾客、电话、项目、人员和状态查询，每页 10 条。详情显示完整预约号和联系方式。

| 当前状态 | 操作和条件 | 结果 |
| --- | --- | --- |
| 待到店 | 当天输入顾客出示的六位核验码 | 已到店 |
| 已到店 | 确认服务完成 | 已完成 |
| 待到店 | 已到预约开始时间，确认未到店 | 已爽约 |
| 待到店 | 前台确认取消 | 已取消 |

已完成保留原排期，取消和爽约释放占用。终态不能重复办理。遇到版本冲突先刷新核对。审计日志可按员工账号、完整单号或动作代码查询，例如 book、move、arrive、finish。改期日志用日期、距零点分钟数和人员编号记录前后变化。

## 5　备份和恢复

备份在数据库运行时执行。妥善保存输出的 SQL 和对应 .sha256。备份包含原有密码摘要和顾客信息，必须使用受控存储。

```sh
node scripts/database.js backup
```

恢复只允许全新空库，先确认新项目名、端口和数据卷未被占用。将下方参数换成实际备份路径。在独立 shell 执行，恢复核验后再切换业务入口。

```sh
WEB_PORT=4351 node scripts/init-env.js .env.recovery
export COMPOSE_PROJECT_NAME=bookingrecovery COMPOSE_ENV_FILES=.env.recovery
docker compose up -d --wait mysql
node scripts/database.js restore-new backups/bookingdesk-时间戳.sql
docker compose up -d --build --wait
```

使用备份时的管理员口令登录新实例，核对门店、角色、排班、订单和审计。恢复失败保留源库，检查文件校验、数据库是否为空以及 MySQL 健康状态。数据库凭据随新环境生成。不要在生产卷上运行验收清理指令。

## 6　开发验收

仅在全新解压的独立副本和空测试卷执行。脚本录入模拟订单、切换权限，用测试容器内的 SQL 模拟已到预约日期，以真实接口办理完成与爽约，不调整系统时钟。测试会访问 Docker。请避开北京时间午夜切日。

```sh
export COMPOSE_PROJECT_NAME=bd19qa CHANNEL=chromium
npm ci
npm run verify
npx playwright install chromium
WEB_PORT=18579 node scripts/init-env.js
docker compose up -d --build --wait
npm test
sh test/restore.sh
```

已安装 Edge 的本机可改用 CHANNEL=msedge。浏览器截图在 review/v3/screens。恢复演练使用独立项目 bd19qarestore 和 18679 端口。完成后可停止两个测试项目，并按需清理仅为测试新建的卷。自动化流程见 [CI](../.github/workflows/check.yml)。
