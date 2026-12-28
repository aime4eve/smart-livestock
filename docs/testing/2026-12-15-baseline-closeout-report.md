# 2026-12-15 b918 基线收口报告

- 执行日：2026-12-15（GitLab note 时间戳为服务端 UTC，对应 +08:00 为 12-15 凌晨）。
- 执行对象：任务正本 docs/testing/2026-12-15-baseline-closeout-zcode-prompt.md 的三项收口事项。
- 环境：dev https://172.22.1.123:19443（自签证书入口），build 921 / release 1.0.1-b918；线上 main.dart.js md5=dfaed709b3b499845decc8616a90c45e（curl 实测与预期一致）。
- 前置确认：MR !84 已合并（merge 54281b27，2026-12-14T16:59:47Z）；#59 已关闭。
- 数据纪律：全程只读核对（浏览器 UI 实测、接口对照、dev/test 库 psql SELECT），未写入任何业务数据，未删除任何数据，未部署，未提交代码。
- 机械核验：本报告与三则 GitLab 正文均通过 python3 -I tools/verify_claims.py，FAIL 0（结果行见文末）。

## 结论总览

| 事项 | 结论 | 关键产物 |
| --- | --- | --- |
| 一：#34 worker 403 收口 | DONE | 新建 issue #124（backend / scope::LVS / type::bug）；#34 追加评论 note 4266；#34 保持 opened |
| 二：#6 关闭收口 | DONE | #6 追加复核对评论 note 4268；#6 已关闭（state=closed） |
| 三：#116 造数清理核对 | DONE | #116 追加清理结论 note 4269；test/dev 两库零残留，无需再删除 |

**基线是否可继续：可以。** 剩余阻塞项：无收口性质阻塞。唯一开口项是 #124（worker 角色访问围栏站点监控被后端 403，属新建缺陷单，按缺陷流程跟进，不阻塞本基线继续）。

---

## 事项一：#34 worker 403 收口 —— DONE

### 复现方法

无头 Chrome（Playwright 1.66.0，channel chrome，390x844 视口，ignoreHTTPSErrors=true）真实 UI 走查 + page.on('response') 全量捕获 /api/v1 请求 + curl 接口对照。注：ZCode 内建浏览器对自签证书直接拒绝（ERR_CERT_AUTHORITY_INVALID，两种进入方式均失败），故按此前回归同款方案改用本地 Playwright 无头 Chrome 承载浏览器实测。

### worker 实测（dev，HKT 主牧场）

- 登录后落 /ranch，围栏页签可进入；围栏状态卡正常渲染（围栏 4 · 在养 59 · 告警 0）。
- 「围栏预警区域」（fenceSiteTitle）区块的「只读监控」（fenceSiteReadOnly）列表**未渲染站点监控行**，显示禁止性空态「还没有围栏预警区域，请联系牧场主配置」（fenceSiteEmptyForbidden，Mobile/mobile_app/lib/l10n/app_zh.arb:7883）；区域行、围栏告警徽标全部不可见——worker 在围栏页签无任何查看围栏告警的入口。
- 网络捕获：worker 会话全程 0 个 >=400 的 /api/v1 请求，也没有任何 GET sites 请求——当前构建前端对 worker 直接跳过该请求（见根因），403 未在 UI 网络面出现。
- 截图：docs/testing/evidence/baseline-closeout-2026-12-15/w1-worker-ranch.png、w2-worker-fence-tab.png（滚屏后页面无视觉变化，故不另存第三张）。

### owner 对照（同步骤）

- 「围栏预警区域」（fenceSiteTitle）区块的「只读监控」（fenceSiteReadOnly）列表正常渲染：站点卡 Main Ranch（安全边界 528.6 ha · 牲畜 59 头）、边界行（安全边界·预警区域范围 528.6 ha · D=50m · 正常）可见，并出现「管理 ›」（fenceSiteManage）入口。
- 网络捕获含 GET /api/v1/farms/{farmId}/sites（实测 farmId=1，200）、GET /api/v1/farms/{farmId}/sites/{siteId}（实测 farmId=1、siteId=1，200）、GET /api/v1/farms/{farmId}/sites/quota（实测 farmId=1，200）。
- 截图：docs/testing/evidence/baseline-closeout-2026-12-15/o1-owner-ranch.png、o2-owner-fence-tab.png、o3-owner-fence-scrolled.png。

### 接口对照（2026-12-15 实测，farmId=1）

- worker 登录态 GET /api/v1/farms/{farmId}/sites → 403，响应体 {"code":"AUTH_FORBIDDEN","message":"权限不足"}（requestId 715d9490-dcfe-4157-a809-9c5136c8a43a）；GET /api/v1/farms/{farmId}/sites/{siteId} 同门禁 403。
- owner 登录态同请求 → 200（返回站点列表，283 字节）。

### 判定（按正本三分框架）

**属功能缺陷（后端权限口径），非前端越权调用。** 依据：

1. 围栏页签是 b918 改版后的站点只读监控面，worker 可进入该页签且 ranch-overview / fence-validation 等只读接口 worker 均 200——UI 明确向 worker 呈现该监控面；
2. 监控列表所需读接口 GET /api/v1/farms/{farmId}/sites 对 WORKER 返回 403：smart-livestock-server/src/main/java/com/smartlivestock/ranch/interfaces/SiteController.java:47 的 @PreAuthorize("hasAnyRole('OWNER', 'B2B_ADMIN')") 未含 WORKER（:102 的站点详情同）；
3. 前端正本（master 54281b27）在 Mobile/mobile_app/lib/features/ranch/presentation/site_management/site_management_controller.dart:46 对非 owner/b2b 角色显式跳过 /sites 请求（代码注释明言 Workers cannot read /sites (backend 403)），即现构建已无越权调用，worker 侧只剩与真实数据不符的禁止性空态；
4. 该后果正是 #34 的原始诉求（牧工无告警入口）在 worker 角色未闭环——区域行与围栏告警徽标随站点列表加载，worker 无法到达。

### GitLab 产物

- 新建 issue（无同类在办工单，已按 search=403/牧工/worker/围栏预警区域 排重）：**#124** http://172.22.1.123/hkt-smart-agentic/l3/smart-livestock/-/issues/124 ，标题 [BUG] 牧工账号访问围栏站点监控返回 403，标签 backend、scope::LVS、type::bug，正文含环境与构建号、账号角色、数据前置、复现步骤、预期、实际、根因、判定、证据与关联 #34 #59；建单正文 verify_claims 11 PASS / 0 FAIL。
- #34 追加评论：note 4266 http://172.22.1.123/hkt-smart-agentic/l3/smart-livestock/-/issues/34#note_4266 （句式：owner 主链路 PASS，worker 403 已由新单 #124 承载）。#34 未关闭（保持 opened）。

---

## 事项二：#6 关闭收口 —— DONE

### 复验证据复核（正本要求三类齐全）

- CRITICAL 告警样本：docs/testing/evidence/fix-verify-2026-12-14/v8b-1-hero.png —— 牧场页 hero 出现「{count} 条严重告警」（heroAttentionAlerts）chip（样本名为 fixverify-V8 的体温异常 CRITICAL 样本），旧告警详情弹窗唯一入口可达。
- 旧告警详情入口 + 发生时间/所在围栏两行字段：docs/testing/evidence/fix-verify-2026-12-14/v8d-2-alert-detail.png —— 弹窗内「发生时间」（alertDetailOccurredAt）=19:25、「所在围栏」（alertDetailFence）=36，均为真实值非 "-"；级别/状态徽章均为中文、无 TEMPERATURE_ABNORMAL / ACTIVE 枚举码回显。
- 以上两张截图均已用图像查看工具逐张核对内容属实；回归口径原文见 docs/testing/2026-12-14-web-regression-closed-issues.md #6 FAIL 明细（note 4041）。
- 修复面代码正本：22a85e68（fix(ranch): localize temperature alerts and backfill fence name in the detail sheet）经 git merge-base --is-ancestor 核实为 origin/master 祖先。

### dev 库只读核对（2026-12-15）

- sl-dev-postgres-1 / smart_livestock，alerts 表（先 \d alerts 确认结构，文本字段为 message）：message ILIKE fixverify / 190502 → 0 行。V8 临时样本（TEMPERATURE_ABNORMAL / CRITICAL / ACTIVE）零残留。
- 当前 CRITICAL ACTIVE 共 2 条，均非本次样本：id=1718522（EPIDEMIC，farm 1，created_at=2026-12-08，为样本清理后基线 critical=1 的正主）、id=20（TEMPERATURE_ABNORMAL，farm 2，created_at=2026-04-08，种子数据）。与 V8 清理后基线 active 45 / critical 1 / fence 0 一致。

### GitLab 产物

- #6 追加复核对评论：note 4268 http://172.22.1.123/hkt-smart-agentic/l3/smart-livestock/-/issues/6#note_4268 （含复验环境、构建号、步骤、结论、样本清理结论、证据路径；verify_claims 7 PASS / 0 FAIL）。
- 关闭：POST state_event=close 成功，#6 state=closed（closed_at=2026-12-14T17:26:09Z，即 +08:00 12-15 01:26）。

---

## 事项三：#116 造数清理核对 —— DONE

### 数据清单（为 #116 创建的合成数据）

| 项 | 值 | 说明 |
| --- | --- | --- |
| 站点 | fixverify-116-190502 | dev 环境 farm 1（HKT 主牧场），2026-12-14 V7 造数会话创建 |
| 边界 | 手动绘制约 141.7 ha | 边界围栏挂在站点下，随站点删除级联清除，原 fenceId 删除后不可枚举 |
| 区域围栏 | 随站点级联删除 | fences.site_id 外键 + fence_zones / fence_livestock_associations 均 ON DELETE CASCADE（\d fences 实核） |
| 所属农场 | dev farm 1（HKT 主牧场） | test 环境未造数（test 全部站点 boundary 为 null 才改在 dev 造数） |
| 残留佐证 | dev fences_id_seq last_value=127、max(id)=117 | 118–127 的 ID 空洞与 V7 会话创建后删除的合成围栏时间窗吻合 |

### 清理核对结果（2026-12-15 只读，test 优先、其次 dev）

- **test 库**（smart-livestock-server-postgres-1 / smart_livestock）：sites / fences / alerts 三表按 fixverify、190502 标识 ILIKE 检索均 0 行；全部 8 个站点逐一核对均为基线或已报备保留（farm 1：HKT Main Ranch 与 回归-35-2026-12-14——后者是 #35 验收按议题明确保留并记录在回归报告 #35 条目，非 #116 造数）。**test 无 #116 造数。**
- **dev 库**（sl-dev-postgres-1 / smart_livestock）：sites / fences / alerts 三表 fixverify、190502 检索均 0 行；sites 全表 7 行逐一核对均为基线（farm 1 仅剩 Main Ranch，与 V7 清理记录一致）；fences 全表 9 行逐一核对全部命中基线名单（轨迹围栏 11-12、饮水区、NIX410-矩形验证、Main Ranch、Watering Zone、NanMei、one、UGP、Poc-001）；孤儿围栏校验（fences LEFT JOIN sites）0 行；audit_logs 按 fixverify 检索 0 行；sites/fences 名称全表对基线名单差集 0 行。**dev 零残留。**

### 删除与保留

- 已删除（V7 会话内完成，本次复核确认无痕）：站点 fixverify-116-190502 及其级联（边界围栏、区域围栏、关联行）。
- 本次无需再删除任何数据；两库现存数据全部为真实基线，不满足"删除"分支的任何前提。
- 不确定归属而保留的数据：无（所有核对均 100% 对齐基线名单）。

### GitLab 产物

- #116 追加清理结论：note 4269 http://172.22.1.123/hkt-smart-agentic/l3/smart-livestock/-/issues/116#note_4269 （数据清单、test/dev 双库核对明细、清理结论齐全；verify_claims 0 claim / 0 FAIL——正文全部为数据名与 SQL 标识，无界面文案/键/路径载体）。#116 保持 closed。

---

## 基线可继续性判定

**可以继续。** 理由：三项收口全部 DONE；dev/test 两库零造数残留（#6 样本、#116 站点均已清除并复核）；#6 已关闭；worker 403 已有独立工单 #124 承载且不阻塞基线（属缺陷跟进流程）。剩余开口项：#124（新缺陷，待排期修复）、#34（保持 opened，其 worker 侧诉求由 #124 承载——是否随之关闭由 #124 修复后统一收口）。

## 证据索引

- 截图：docs/testing/evidence/baseline-closeout-2026-12-15/（w1-worker-ranch.png、w2-worker-fence-tab.png、o1-owner-ranch.png、o2-owner-fence-tab.png、o3-owner-fence-scrolled.png）
- 历史复验证据：docs/testing/evidence/fix-verify-2026-12-14/（v8b-1-hero.png、v8d-2-alert-detail.png；V7 系列 v7-*.png）
- 回归口径：docs/testing/2026-12-14-web-regression-closed-issues.md
- GitLab：#124（新建）、#34 note 4266、#6 note 4268 + closed、#116 note 4269
- 执行脚本（临时产物，不入仓库）：/tmp/baseline-closeout/（helpers.js、t1-worker.js、t2-owner.js、三则正文临时文件）

## verify_claims 结果

- /tmp/baseline-closeout/issue-worker-403-body.md（#124 建单正文）：11 PASS / 0 FAIL
- /tmp/baseline-closeout/note-34.md（#34 评论）：1 PASS / 0 FAIL
- /tmp/baseline-closeout/note-6.md（#6 评论）：7 PASS / 0 FAIL
- /tmp/baseline-closeout/note-116.md（#116 评论）：0 claim / 0 FAIL
- 本报告（docs/testing/2026-12-15-baseline-closeout-report.md）：10 PASS / 0 FAIL
