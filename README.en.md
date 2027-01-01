[中文](README.md) | [English](README.en.md)

# BookingDesk · Multi-branch appointments

[ZhiHua Technology (Shanghai Rujing Zhihua Information Technology Co., Ltd.)](https://www.zhuatech.cn/) · v1.0.0

Customers reserve a continuous time slot with a staff member. Reception teams use a daily calendar. A 90-minute service needs six consecutive 15-minute intervals with capacity available throughout.

Licensing and customization · [han@zhuatech.cn](mailto:han@zhuatech.cn) · [jack@zhuatech.cn](mailto:jack@zhuatech.cn) · WhatsApp [+86 17521234993](https://wa.me/8617521234993)

[Installation](#installation) · [Operator guide in Chinese](docs/operations.md) · [Non-commercial license](LICENSE)

![Daily calendar](docs/images/calendar-1440.png)

## Customer appointments

Choose a branch, staff member, service and date. Each booking uses one place. Show the six-digit code at reception, or change or cancel before the start time.

<img src="docs/images/booking-390.png" width="230" alt="booking 390"> <img src="docs/images/order.png" width="230" alt="order"> <img src="docs/images/receipt.png" width="230" alt="receipt">

<img src="docs/images/move.png" width="230" alt="move"> <img src="docs/images/cancel.png" width="230" alt="cancel"> <img src="docs/images/cancelled.png" width="230" alt="cancelled">

## Reception

Daily counts use Beijing time. Search and filter appointments, verify arrival, mark completion or record a no-show after the start time.

<img src="docs/images/calendar-390.png" width="230" alt="calendar 390"> <img src="docs/images/detail-390.png" width="230" alt="detail 390"> <img src="docs/images/nav.png" width="230" alt="nav">

![verify](docs/images/verify.png)

## Services and shifts

Set duration and capacity. Override hours, breaks and days off by date. A shift change that would displace a booking is rejected.

![schedule](docs/images/schedule.png)

<img src="docs/images/settings-mobile.png" width="230" alt="settings mobile"> <img src="docs/images/shift-mobile.png" width="230" alt="shift mobile"> <img src="docs/images/duration.png" width="230" alt="duration">

## Access and audit

Reception access is scoped to a branch. Administrators maintain accounts, roles, departments and navigation, and review the audit trail.

![accounts](docs/images/accounts.png)

![roles](docs/images/roles.png)

![audit](docs/images/audit.png)

More screenshots with synthetic data

[booking 1366](docs/images/booking-1366.png) · [store b](docs/images/store-b.png) · [filtered](docs/images/filtered.png) · [detail 1366](docs/images/detail-1366.png) · [retry](docs/images/retry.png) · [shift](docs/images/shift.png) · [staff edit](docs/images/staff-edit.png) · [orgs](docs/images/orgs.png) · [menus](docs/images/menus.png) · [login](docs/images/login.png) · [calendar 360](docs/images/calendar-360.png) · [booking 360](docs/images/booking-360.png)

## Installation

Use Node.js 24 and Docker Compose v2 in the extracted source directory.

```sh
node scripts/init-env.js
docker compose up -d --build --wait
```

Open [customer booking](http://127.0.0.1:4349/) or [merchant sign-in](http://127.0.0.1:4349/admin.html). The initial admin password is generated in the private .env file. Change it in staff accounts. Use same-origin HTTPS and COOKIE_SECURE=true outside localhost. Run `node scripts/database.js backup` for a checksummed SQL backup. Restore only into an empty database.

## Design and limits

Vue 3, Vite and local Wind assets serve both interfaces. Java 21 and Spring Boot 4.0.7 use JDBC and Flyway on MySQL 8.4. Store-level row locks serialize changes. A failed reschedule leaves the original booking intact. The [CI suite](.github/workflows/check.yml) exercises concurrent requests, permissions, browser flows and recovery on disposable databases.

Two configurable branches, one break per day and a 30-day horizon. Customers need the original browser cookie for self-service. No SMS, payment or WeChat integration. Report defects with redacted steps in [Issues](https://github.com/zhuatech-han/zhuatech-bookingdesk/issues). Email security reports privately.

## Licensing and contact

Personal study, research and non-commercial exchange only. Commercial use, enterprise deployment and customization require prior written permission. Provided as is under the [license](LICENSE). [Third-party terms](vendor/README.md) apply.

| WeChat zhuatech | WeChat zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="WeChat zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="WeChat zhuatech2"> |

[unslop](https://github.com/heydamir/unslop) by Damir Sokolovsky (@heydamir) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)
