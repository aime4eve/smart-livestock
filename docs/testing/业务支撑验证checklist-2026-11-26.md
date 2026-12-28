# 智慧畜牧解决方案 业务支撑验证 Checklist（2026-11-26 下午）

> 目标：一个下午完成端到端业务主线验证，确认平台对"入驻 → 设备接入 → 牧场运营 → 健康预警 → 订阅授权"全链路的业务支撑能力。
> 性质：业务主线人工走查，不是全量回归（单测基线另计，见 §11）。
> 环境：默认 **dev**（`http://172.22.1.123:19080`）；Flutter Web 连接参数 `--dart-define=API_BASE_URL=http://172.22.1.123:19080/api/v1`。涉授权/部署形态才启用 86（HOSTED）/223（ONPREM）。
> 规则：每项记录"通过 / 不通过 / 阻塞"；不通过项登记问题清单（BUG-01 起），附复现步骤与截图；**没有实际执行的验证不得勾选**。
> 旅程正本：`docs/product/customer-journey.md`（2026-11-18 基线，release 769 / 0.7.1）。

---

## 0. 开工准备（约 15 分钟，P0）

- [ ] 环境↔容器↔库名核对：dev 后端栈 + `sl-dev-postgres-1`（经验 #25，执行 SQL 前必核）
- [ ] 后端判活：`/actuator/health` 502→401 属启动中正常轨迹（该端点要认证）；**种子账号登录 200 才算可用**（经验 #23）
- [ ] 前端生效核验：容器内 `main.dart.js` md5 对比本地构建产物（经验 #6/#23）
- [ ] 种子账号登录验证（凭据事实源 `docs/reference/deployment.md` §种子数据登录凭据）：
  - super_admin：`Admin@hkt.com`（现密码 `Hkt@Super2026!`）
  - platform_admin：`13800000000`
  - b2b_admin：`13900139000`
  - owner：`13800138000`
- [ ] 种子数据就绪核对（`docs/reference/seed-data-landscape.md`）：Demo 租户 2 牧场 / 60 牲畜 / 6 围栏 / 23 告警 / 100 设备 / premium 订阅 / Demo API Key
- [ ] 准备记录介质：问题清单表 + 截图目录

---

## 1. 平台入驻主线（SUPER_ADMIN / platform_admin，约 45 分钟，P0）

> 旅程：`docs/product/customer-journey.md` §2.1

- [ ] 超管登录 → `/select-context` 选择角色进入；审计出现 `AUTH_CONTEXT_SWITCHED`（NIX-306）
- [ ] 创建租户（TenantCreatePage）+ 免费试点授权（365 天，统一截止日 2027-09-30，可按租户指定当地日期）
- [ ] 进入租户详情 → 新增用户 b2b_admin / owner / worker；默认密码 `Default@123`，新用户**首登强制改密**并实际走一遍
- [ ] 租户启停管理；租户/牧场时区配置生效
- [ ] 设备跨租户移交（`/admin/devices/transfer`）：EUI 归属核查 + 审计留痕
- [ ] 订阅健康总览：到期分组 + 运营动作列（NIX-324/334）+ 数据导出监管（NIX-325）
- [ ] 部署授权入口 `/admin/deployment-license` 可达（NIX-184）
- [ ] API 授权审批流：申请 → 审批
- [ ] 负向：非 platform_admin 角色访问平台管理端点 → 403（详细用例 `docs/testing/test-cases/tc-server-identity.md`）

## 2. B 端管理主线（b2b_admin，约 20 分钟，P0）

> 旅程 §2.2，入口 `/b2b/admin`（左侧 NavigationRail）

- [ ] 登录自动重定向到 `/b2b/admin`；到期横幅可"稍后提醒"
- [ ] 概览看板（B2bDashboardPage）数据非空
- [ ] 创建牧场 → 分配给 owner（B2bFarmListPage）——新牧场在 owner 端可见
- [ ] 合同信息（B2bContractPage）、对账/分润明细（B2bRevenuePage → RevenueDetailPage）
- [ ] 旗下牧工管理（B2bWorkerManagementPage → WorkerDetailPage）

## 3. 牧场主主线（owner，约 60 分钟，P0 核心）

> 旅程 §2.3，登录重定向 `/ranch`，底部导航栏 Shell

- [ ] 多标识登录：账号 / email / 手机号（E.164）任一可登录（PR #132）
- [ ] 牧场总览：GPS 地图渲染（瓦片三级降级正常）、牲畜概览、健康预警、场景卡
- [ ] 告警管理：列表 / 标记已读 / 关闭告警（dismiss：ACTIVE→DISMISSED，V26 告警模型）
- [ ] 围栏管理：创建 / 编辑 / 删除电子围栏；GPX 导入（NIX-213）
- [ ] 牲畜详情：个体信息、传感器数据曲线、饮水事件（NIX-256）、生理事件流
- [ ] 发情确认回流与评分解释（NIX-286/390）：解释页可达、确认后状态回流
- [ ] 分娩预警（NIX-381/389）链路出数
- [ ] 设备管理：GPS 追踪器 / 瘤胃胶囊列表；TB 开通向导；网关位置与覆盖诊断（NIX-219/220/256）
- [ ] 牧工管理（`/mine/workers`）：添加 / 移除牧工
- [ ] 订阅：到期横幅 + 导出权卡倒计时；订阅升级（SubscriptionPlanPage → CheckoutPage）走通
- [ ] 数据统计（StatsPage）、离线地图管理（OfflineTileManagementPage）、API 授权管理（MineApiAuthPage）可达
- [ ] 负向：`/admin` 前缀被守卫重定向回 `/ranch`（后台管理 Tab 已移除）

## 4. 牧工主线（worker，约 15 分钟，P0）

> 旅程 §2.4，底部导航栏 4 Tab

- [ ] 可见范围正确：看板 / 地图 / 告警 / 我的（+围栏）
- [ ] 告警：查看 / 标记已读 / 关闭（dismiss，后端允许 WORKER）
- [ ] 围栏：仅查看，无创建/编辑/删除入口
- [ ] 网关/覆盖诊断可查（NIX-219/220）
- [ ] 负向：后台管理、牧工管理、订阅管理、设备管理均不可达

---

## 5. 设备—遥测—GPS 链路（约 40 分钟，P1）

> 详细用例 `docs/testing/test-cases/tc-server-iot-device.md`、`tc-server-gps-telemetry.md`

- [ ] 设备注册（license 绑定）→ 安装到牲畜（installations）全流程
- [ ] 遥测入库：温度 / 瘤胃蠕动 / 活动量时序数据可查、曲线可渲染
- [ ] GPS 链路：ingest 事务只写 `gps_ingestion_tasks`，由调度器异步写 `gps_logs`；轨迹地图可回放（工程基线，AGENTS §2）
- [ ] GPS 幂等：同 `(device_id, recorded_at)` 重复上报不入量
- [ ] 验证数据规范：压测/验证数据用明确时间窗 + `MANUAL_IMPORT` source；结束后清理并恢复设备快照
- [ ] 告警联动：围栏越界 → 自动生成告警（Phase 1 Ranch 基础链路）

## 6. 健康与 AI（约 30 分钟，P1）

> 详细用例 `docs/testing/test-cases/tc-server-health.md`、`tc-server-datagen.md`

- [ ] 温度 / 蠕动 / 发情分析引擎出数（时序分区表 `temperature_logs` / `rumen_motility_logs` / `activity_logs` 有新数据）
- [ ] L1 异常检测自动链路（NIX-243）：HealthAnomalyScheduler 调度触发 → 告警生成 → ai_reader 只读账号可用 → 前端历史曲线挂载
- [ ] 异常评分（`anomaly_scores`）与前端展示一致
- [ ] datagen 仿真控制台：启停、设备范围、清理、审计可用；**输出标注"仿真口径"，不得与真实效果混充**（AGENTS §2 红线）

## 7. 订阅与 License 门控（约 30 分钟，P1）

> 详细用例 `docs/testing/test-cases/tc-server-licensing.md`、`tc-app-subscription-license.md`、`docs/testing/market-beta-test-cases.md`

- [ ] FeatureGate 按 tier（basic/standard/premium/enterprise）控制功能可见性；锁定功能显示升级提示覆盖层
- [ ] 配额引擎：牲畜 / 围栏 / 牧工 / 设备超 license 配额 → 导入/创建被拒 `LICENSE_QUOTA_EXCEEDED`
- [ ] License 生命周期抽测：试点创建 / 授权导入 / 过期降级 / 续费激活（market-beta TC-B 系列）
- [ ] 部署模式隔离：HOSTED 调地端 API 拒绝、ONPREM 调试点 API 拒绝、PENDING_ACTIVATION 阻断业务 API（market-beta TC-C 系列）
- [ ] enforcement 放行清单：`/health`、登录/refresh、deployment-license、admin/tenants 始终可达

## 8. Open API / Analytics（约 20 分钟，P2）

> 详细用例 `docs/testing/test-cases/tc-app-admin-tools.md`、`docs/api-contracts/open-api.md`

- [ ] API Key 生命周期：申请 → 平台审批 → 启用 → 限流生效 → 统计聚合可见
- [ ] Open API（`/api/v1/open/**`）带 Key 访问正常；跨租户数据不可见
- [ ] 三端隔离：`/api/v1` vs `/api/v1/admin` vs `/api/v1/open` 互不越界（契约 `docs/api-contracts/api-overview.md`）

---

## 9. 横切质量项（穿插在各主线中执行）

- [ ] **牧场切换数据刷新**（P0，AGENTS §5）：所有 farm-scoped 页面在切换 activeFarmId 后自动刷新；任一页面仍显示旧牧场数据即记 BUG（Repository 需走 `farmGet()`、Controller 需继承 FarmScoped* 基类）
- [ ] **多租户越权**（P0）：A 租户 token 访问 B 租户资源 → 404/403，无数据泄漏
- [ ] **i18n**（P1，AGENTS §4.1）：界面切英文无硬编码中文残留；后端按 `Accept-Language` 返回对应语言
- [ ] **审计留痕**（P1）：关键操作（上下文切换、设备移交、授权变更、告警处置）在 AuditLog 可查
- [ ] **页面可达性倒查**（P1，经验 #25）：每个新/关键页面明确"哪个角色、从哪个入口、几次点击到达"；入口缺失=未完成

## 10. 部署形态验证（可选，P2，仅当下午需覆盖 86/223）

- [ ] 86（HOSTED）/223（ONPREM）生效判据：容器内 `main.dart.js` md5 对比本地 + 种子账号登录 200
- [ ] 223 ONPREM 部署授权行为 + 免 sudo 资源预检口径（MIN_MEM_GB=15 / MIN_DISK_GB=50，仅升级场景）

## 11. 收口（约 15 分钟，P0）

- [ ] 问题清单汇总：编号 / 角色 / 页面或端点 / 复现步骤 / 截图 / 环境与版本
- [ ] 通过项证据齐备：关键端点 curl 输出（200 且业务字段非空）、主旅程截图
- [ ] 单测基线说明：后端全量单测存在 **19 个既有失败**（14 个 Testcontainers Docker 环境初始化 + 5 个 `AlertReadStatusTest` mock 债务）——属单测基线，不在本次业务验证范围内，判断回归时对比失败集合是否扩大（AGENTS §1）
- [ ] 结论判定：给出"业务支撑可用 / 有条件可用（阻塞项清单）/ 不可用"结论及阻塞项

---

## 附：详细用例索引（走查中遇到疑点时查）

| 范围 | 文档 |
|---|---|
| 旅程与权限正本 | `docs/product/customer-journey.md`、`user-journey-guide.md` |
| App 端分模块用例 | `docs/testing/test-cases/tc-app-*.md`（auth-tenant / alerts / fence / livestock-health / devices / gps-quality / subscription-license / drinking / admin-tools / core-infra） |
| 服务端分模块用例 | `docs/testing/test-cases/tc-server-*.md`（identity / ranch-* / iot-device / gps-telemetry / health / commerce / licensing / datagen / integration / platform-shared） |
| 授权 / License 专项 | `docs/testing/market-beta-test-cases.md`（NIX-184） |
| API 契约 | `docs/api-contracts/`（api-overview / app-api / admin-api / open-api） |
| 凭据与环境 | `docs/reference/deployment.md` |
| 种子数据全景 | `docs/reference/seed-data-landscape.md` |

> 时间预算合计 ≈ 4.5h；若需压缩到 3h 内：P0 主线（§0–§4 + §9 横切 P0 项 + §11）保底，P1 抽测，P2 跳过。
