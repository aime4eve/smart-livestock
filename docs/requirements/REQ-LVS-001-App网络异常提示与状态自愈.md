---
id: REQ-LVS-001
type: requirement
title: App 网络异常提示与状态自愈
status: accepted
version: "1.0"
scope: LVS
owners: []
reviewers: []
covers: []
verifies: []
implements: []
linear: ["docs/program#9"]
supersedes: []
deprecated-by: null
updated: 2026-12-04
---

# REQ-LVS-001 App 网络异常提示与状态自愈

> 立项：2026-12-04 Lead 裁决 accept。锚单 [`docs/program#9`](http://172.22.1.123/hkt-smart-agentic/docs/program/-/issues/9)；现场证据 [`l3/smart-livestock#63`](http://172.22.1.123/hkt-smart-agentic/l3/smart-livestock/-/issues/63)。

## 背景与上下文

2026-12-04 07:02，iPhone 真机（TestFlight v1.0.0-b780，test 环境，手机开 VPN）点「登录」后 15 秒超时，界面红条显示英文异常原文：

```
加载失败: TimeoutException after 0:00:15.000000: Future not completed
```

服务器侧确认**没有收到该时段任何请求**（test/dev nginx 访问日志 0 条，公网巡检 240 次/小时 0 失败），关掉 VPN 后 07:10:37 登录成功。即：不是服务端故障，是 App 在网络不可达时的反馈形态不合格。

同一现场还暴露第二个问题：登录页的「云端托管版」标识依赖启动时一次性获取的 `GET /api/v1/deployment-info`，失败即吞掉错误且运行期不再重试，网络恢复后标识不回来，用户必须彻底关闭 App 重开。

## 目标

1. **讲人话**：App 内所有「连不上服务器」类异常（超时、断网、连接被拒、证书错误）统一映射为用户可读的本地化文案，中英文成对；技术细节只进日志，不上界面。
2. **能自愈**：部署信息获取失败后保留可重试状态，网络恢复时自动补取，不依赖重启 App；成功前不得阻塞登录。

## 非目标

- 不限制或改造 VPN/代理的使用方式（服务端与公网入口本就无来源限制）；
- 不调整 15 秒统一超时时长（`api_client.dart:15`）；
- 不对 `app_route.dart:46` 写死中文的入口标签做国际化（本次范围外，另记）；
- 不改服务端任何行为、无数据迁移。

## 需求条目

| 条目 | 描述 | 优先级 | 验收口径 |
| --- | --- | --- | --- |
| REQ-LVS-001.1 | 网络类异常统一转换：提供单一转换函数，覆盖超时/断网/连接被拒/证书错误，映射到 l10n 资源；24 处调用点改用该函数 | P1 | 断网、开不通的 VPN、关闭网络三种状态下，登录页与抽查的列表/详情页均显示中文（英文环境为英文）文案，界面无异常类名 |
| REQ-LVS-001.2 | 服务端业务提示原样保留：账号密码错误、业务校验失败不受本次改造影响 | P1 | 与改造前文案逐字一致 |
| REQ-LVS-001.3 | 部署信息失败后可重试：App 回前台或重新进入登录页时重取，需次数上限、静默失败 | P1 | 断网冷启动 → 恢复网络 → 「云端托管版」标识出现，无需杀 App |
| REQ-LVS-001.4 | 离线授权部署下不误显示合同管理入口 | P2 | 取数失败时按「未知」处理，不显示入口（子单②实现） |

## 验收口径

- 手机开一个不通的 VPN、再关掉 Wi-Fi 与蜂窝，各试一次：登录页、列表页、详情页提示均为可读本地化文案；
- 界面与日志分离：界面无 `TimeoutException` / `SocketException` 字样，日志保留原始异常；
- 断网冷启动后恢复网络：「云端托管版」标识自动出现，合同管理入口不误显示；
- 原单给出的检索命令结果为空：`grep -rn 'commonLoadFailed}: ' Mobile/mobile_app/lib --include='*.dart' | grep -v '/l10n/'`；
- 新增文案中英文成对；`flutter analyze` 无报错；相关测试通过；dev 部署后截图两张（超时、断网各一）。

## 关联

- 锚单：`docs/program#9`（type::epic，收口条件：两子单 closed + 记录 Release）
- 子单①：`l3/smart-livestock#63` — 24 处提示本地化（REQ-LVS-001.1/.2）
- 子单②：`l3/smart-livestock#79` — 部署信息重试（REQ-LVS-001.3/.4）
- 现场证据：原单正文的时间线表与 nginx 日志对照
- 追溯矩阵：`docs/traceability-matrix.md`（子单实现后回填 TC 映射）
