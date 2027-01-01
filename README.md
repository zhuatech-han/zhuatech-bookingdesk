[中文](README.md) | [English](README.en.md)

# BookingDesk · 知华综合预约系统

[知华科技（上海如静知华信息科技有限公司）](https://www.zhuatech.cn/) · v1.0.0

顾客按门店、服务和人员预约，前台按日查看到店安排。以摄影工作室为例，90 分钟写真需要连续六个 15 分钟时段都有余量。中间遇到午休或满员，系统会排除这个起始时间。

**商业授权与定制**　微信 `zhuatech`、`zhuatech2` · [微信二维码](#授权与联系) · [han@zhuatech.cn](mailto:han@zhuatech.cn)

[安装启动](#安装启动) · [部署与操作手册](docs/operations.md) · [非商业许可](LICENSE)

![门店预约日历](docs/images/calendar-1440.png)

## 顾客预约

选择门店、人员、服务和日期，按起始时间查看剩余名额。每单占一个名额。预约后凭六位核验码到店，开始前可以改期或取消。

<img src="docs/images/booking-390.png" width="230" alt="选择时段"> <img src="docs/images/order.png" width="230" alt="确认预约"> <img src="docs/images/receipt.png" width="230" alt="到店凭证">

<img src="docs/images/move.png" width="230" alt="改期"> <img src="docs/images/cancel.png" width="230" alt="取消确认"> <img src="docs/images/cancelled.png" width="230" alt="已取消">

## 前台办理

日历按北京时间显示每日订单数，支持搜索、状态筛选和翻页。前台核对到店码，再登记完成。未到店的顾客到预约时间后可登记爽约。

<img src="docs/images/calendar-390.png" width="230" alt="手机日历"> <img src="docs/images/detail-390.png" width="230" alt="预约详情"> <img src="docs/images/nav.png" width="230" alt="导航">

![核验失败](docs/images/verify.png)

## 服务与排班

设定服务时长和员工容量，按天调整工作时段、休息和全天休假。系统拒绝覆盖已有预约的缩班。

![排班](docs/images/schedule.png)

<img src="docs/images/settings-mobile.png" width="230" alt="手机排班"> <img src="docs/images/shift-mobile.png" width="230" alt="当日班次"> <img src="docs/images/duration.png" width="230" alt="服务时长">

## 权限与审计

前台按门店授权，角色、部门、菜单和审计均可单独查看。

![员工账号](docs/images/accounts.png)

![角色](docs/images/roles.png)

![审计](docs/images/audit.png)

更多实测截图，均使用模拟数据

[桌面预约](docs/images/booking-1366.png) · [切换门店](docs/images/store-b.png) · [查询结果](docs/images/filtered.png) · [桌面详情](docs/images/detail-1366.png) · [读取重试](docs/images/retry.png) · [桌面排班](docs/images/shift.png) · [账号编辑](docs/images/staff-edit.png) · [部门](docs/images/orgs.png) · [菜单](docs/images/menus.png) · [登录](docs/images/login.png) · [窄屏日历](docs/images/calendar-360.png) · [窄屏预约](docs/images/booking-360.png)

## 安装启动

解压源码，在工程根目录使用 Node.js 24 和 Docker Compose v2 执行以下命令。

```sh
node scripts/init-env.js
docker compose up -d --build --wait
```

访问 [顾客预约](http://127.0.0.1:4349/) 或 [商户登录](http://127.0.0.1:4349/admin.html)。初始账号 admin，随机口令写入本机 .env，登录后在员工账号页修改。跨设备使用需同源 HTTPS 并开启 COOKIE_SECURE。执行 `node scripts/database.js backup` 生成带校验文件的 SQL 备份。仅能恢复至空库。

## 实现与边界

[Vue 3、Vite 和本地 Wind 主题](frontend/src)提供顾客端和商户端。[Java 21、Spring Boot 4.0.7](backend)使用 JDBC 访问 MySQL 8.4，数据库结构由 [Flyway](backend/src/main/resources/db/migration) 管理。写入按门店加行锁，改期在原单事务内检查新时段，失败保留原约。[自动验收](.github/workflows/check.yml)覆盖并发、权限、浏览器流程和恢复演练，仅在独立空库执行。

本版固定两个可配置的门店，每天一段休息，可约含今天在内的 30 天。自助查询依赖原浏览器 Cookie。未接入短信、支付或微信。请在 [问题反馈](https://github.com/zhuatech-han/zhuatech-bookingdesk/issues) 提交脱敏复现步骤，安全问题请私下联系邮箱。

## 授权与联系

仅供个人学习、技术研究和非商业交流。商业使用、企业私有化部署及定制开发须事先取得书面授权。详见[许可](LICENSE)及[第三方说明](vendor/README.md)。软件外包、系统集成与技术支持请联系[知华科技](https://www.zhuatech.cn/)或 [jack@zhuatech.cn](mailto:jack@zhuatech.cn)。

| 微信 zhuatech | 微信 zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="微信 zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="微信 zhuatech2"> |

[unslop](https://github.com/heydamir/unslop) by Damir Sokolovsky (@heydamir) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)
