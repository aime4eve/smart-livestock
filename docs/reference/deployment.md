# 部署与环境参考

> 本文件从 AGENTS.md 拆分而来，按需引用，不随会话全量加载。

## 双环境隔离（test / dev）

单台服务器（172.22.1.123，32 核 / 126GB 内存）运行两套完全隔离的 docker-compose stack：

| 环境 | 角色 | HTTP（仅 308 跳转） | HTTPS（nginx 入口） | compose 文件 | 项目名 | env 文件 |
|------|------|--------------------|--------------------|-------------|--------|---------|
| **test** | 现有 stack | `18080` | `18443` | `docker-compose.test.yml` | `smart-livestock-server` | `.env` |
| **dev** | 新建 stack | `19080` | `19443` | `docker-compose.dev.yml` | `sl-dev` | `.env.dev` |

两套 stack 共享同一份 Dockerfile 和构建产物，各自独立的 PostgreSQL / Redis / RocketMQ / volume，互不干扰。设计文档：`docs/superpowers/specs/2026-07-01-dev-test-env-isolation-design.md`

## blade 平台环境对应

> 2026-10-16 用户裁决更新：blade 服务统一注册于 Nacos（172.22.3.16:8848，凭据不入库），blade 侧按 Nacos 命名空间分环境；本项目仍走 URL 直连，不注册 Nacos。

dev stack ↔ blade SIT「AI智能体测试-测试环境」（172.22.2.237，Nacos 命名空间 993151ce…），test stack ↔ blade 客户试用「AI智能体测试-客户试用环境」（172.22.4.17，命名空间 3292a83b…）。密钥（client-id/client-secret/tenant-id）在远程 `.env` / `.env.dev` 手动维护。

**地址同步机制（2026-10-16 落地）**：blade 地址 4 项（device/license base-url、oauth2 token-uri、service-user-id）的事实源在 Nacos `smartlivestock` 命名空间（dataId `smartlivestock-blade-dev.yaml` / `-test.yaml`），由启动期组件 `NacosRemoteConfigLoader` 通过 HTTP v1 API（8848）拉取注入——blade 侧变更流程 = Nacos 控制台改配置 + 重启进程（用户裁决 2026-10-16：接受重启生效，无需热刷新）。要点：①刻意不用官方 nacos-config starter（其 gRPC 端口 9848/9849 从部署机 123 不可达）；②零新增依赖（RestTemplate/Jackson/snakeyaml）；③失败自动回落本地默认（optional 语义，启动日志可见 outcome）；④优先级 OS env > Nacos > application.yml 默认（.env 中地址项已注释，留作紧急覆盖通道）；⑤release/ONPREM 不设 `NACOS_CONFIG_ENABLED`，行为与以前完全一致（86/223 后续规划走 HKT-DeviceHub，不对 Nacos 做依赖，用户裁决 2026-10-16）。

历史备注：2026-10-16 前 dev 曾对接「AI智能体开发」（172.21.2.41）；该环境的 device 服务后迁至 172.22.16.54:8100（auth 留在 172.21.2.41:8108），随裁决废弃，不再对接。

## 验证机环境归属与采集对接

**86（HOSTED）= dev 环境载体、223（ONPREM）= test 环境载体**：两台验证机的采集对接复用同环境凭据（事实源：123 远程 `.env.dev` / `.env`）。三条通道端点：TB 遥测 `http://172.22.3.105`、NS 设备预置 `http://172.17.201.15`（均为 application.yml 默认值）、blade 按上表环境对应。当前接入状态与操作/验证步骤见 `docs/deployment/release-deployment-playbook.md` §9（2026-09-12：223 全套已通，86 的 TB+NS 已通；blade 侧待开通状态随 2026-10-16 dev 切换 SIT 后需按新地址 172.22.2.237 重新评估网络策略，且 dev 网段从开发机直连不可达，连通性必须在部署机上验证）。

blade SIT/客户试用是两套独立平台：OAuth2 client（`hkt_openapi`）相同，服务账号在两套库中各自存在——**SIT 与客户试用同用服务账号 `2074385063398711296`（sub=SmartLivestock Service，实测两套均可换票）**；旧「AI智能体开发」账号 `2079382969422938112` 仅存在于废弃的旧 dev 环境。新建环境需按 `business-platform/hkt-blade-device-docking/README.md` 自助流程创建服务账号。设计文档：`docs/superpowers/specs/2026-07-21-blade-env-mapping-design.md`

## HKT-DeviceHub 共享接入通道

统一设备接入微服务 HKT-DeviceHub（仓库 `98-hkt-iot/HKT-DeviceHub/`，独立部署，dev 主机 172.17.10.206）收口 ThingsBoard 设备注册与遥测采集。本项目作为消费方接入：

- 遥测：远程消费 DeviceHub 自带 RocketMQ 集群的 `DEVICEHUB_TELEMETRY_FRAME`（tag=LIVESTOCK，group `devicehub-livestock`），由 `iot/infrastructure/mq/DeviceHubChannelConsumer` 汇入统一入口 `TelemetryIngestionService.ingest(..., TelemetrySource.THINGSBOARD)`，幂等沿用 `(device_id, report_time)`。
- 注册：`TbDeviceProvisioningController` 的 provision/import/reconcile 端点在开关开启时改走 DeviceHub REST（Feign 直连 URL），本地仍落 `tb_device_bindings`。
- 配置块 `smartlivestock.devicehub.*`（环境变量 `SMARTLIVESTOCK_DEVICEHUB_ENABLED/SERVICE_URL/MQ_NAME_SERVER/MQ_TOPIC/MQ_CONSUMER_GROUP`），enabled 默认 false；与本地 TB 通道（`SMARTLIVESTOCK_TB_*`）并行灰度，比对达标后关闭本地通道（`SMARTLIVESTOCK_TB_ENABLED=false`），保留代码作回切备份。
- 事件契约见 DeviceHub 仓库 `docs/telemetry-event-contract.md`；帧解析规则与本地 TB 通道共用 `TbTelemetryFrameParser` 的映射。

## 一键部署（本地执行）

```bash
cd smart-livestock-server
./scripts/deploy.sh dev    # 部署到 dev 环境（HTTPS :19443，:19080 仅 308 跳转）
./scripts/deploy.sh test   # 部署到 test 环境（HTTPS :18443，:18080 仅 308 跳转）
```

脚本内部流程：编译 bootJar → rsync 同步代码（排除 .git/.gradle/.env/.env.dev 等）→ 远程清理旧 JAR → docker compose build + up → docker image prune。

注意事项：
- `.env`（test）和 `.env.dev`（dev）在远程手动维护，不随 rsync 覆盖
- `.env.example` / `.env.dev.example` 是可提交的键契约；非敏感默认值优先放在 `application.yml` 或 compose 默认值，远程 env 只维护真实环境值、开关和凭据，避免部署漂移
- `SMARTLIVESTOCK_TB_*` 与 `SMARTLIVESTOCK_NS_*` 只有在对应 `*_ENABLED=true` 且 username/password 均非空时才可启用；`.local/device-autoconfig.md` 只记录凭据来源，不保存明文密码
- `deploy.sh` 会先执行 `scripts/check-env.sh` 远程只读校验；应用启动也会对已启用的 TB/NS 客户端做凭据非空校验，配置缺失时 fail fast
- 同步 dev 基础配置到 test 使用 `scripts/sync-env-dev-to-test.sh`；脚本会保留 test 的 DB 密码、blade 配置和 simulator API key，并为占位 JWT 生成 test 独立值。先 `dry-run` 再 `apply`
- tile-worker 的 Dockerfile 需要联网下载 docker-ce-cli，若服务器无法访问 download.docker.com，dev stack 可复用 test 已构建的镜像（`docker tag smart-livestock-server-tile-worker:latest sl-dev-tile-worker:latest`）
- Flutter 连接环境通过运行参数切换，不改代码：`--dart-define=API_BASE_URL=https://172.22.1.123:19443/api/v1`（dev）或 `:18443`（test）。#81 起内网 dev/test 只走 HTTPS（自签证书 CN=smart-livestock-intranet，SAN IP:172.22.1.123，由 `smart-livestock-server/infrastructure/nginx/gen-dev-cert.sh` 生成，有效期 3650 天；当前证书 2026-12-13 签发、2036-12-10 到期，重新生成后需同步 Android `network_security_config` 引用的 `@raw/dev_intranet_tls` 并重新构建 App）。Flutter Web 浏览器首访自签证书需手工信任/继续；明文 80 端口全量 308 跳转 HTTPS，不再承载登录请求体

## 种子数据登录凭据

| 角色 | 登录 identifier | 密码 | 说明 |
|------|----------------|------|------|
| super_admin（超级管理员） | 账号登录 `Admin@hkt.com`（2026-10-20 由 `Admin@HKT` 改名） | `Hkt@Super2026!` | 首登改密已完成（2026-10-20 v0.6.1-b763 发版，dev/test 均生效）；登录后选角色进入系统（2026-10-19 设计）；仅 Flyway 种子建号 |
| platform_admin（平台管理员） | `+8613800000000`（裸号 `13800000000` 也可登录，见下方说明） | `123` | 平台级管理，无租户归属 |
| b2b_admin（B端管理员） | `+8613900139000`（裸号同上） | `123` | B端管理员，关联 Demo 租户（V13 seed） |
| owner（牧场主） | `+8613800138000`（裸号同上） | `123`（2026-12-11 重置为 `123`，原 `Hkt@Owner2026!` 已失效） | Demo 租户 owner，关联主牧场 |
| worker（牧场员工，V16 seed） | `+8613800138001` | `123` | Demo 租户员工 |
| E2E 冒烟账号（id=15） | `+861399990017` / 账号 `e2e_lock_test` | `Zcode#B780x5`（2026-12-12 终测重置；标准无牧场 owner 验收账号，登录落空态引导页） | 专用于无牧场空态/改密类场景验证 |

**已核对命令（2026-12-13，dev 环境）**：

```bash
# 逐账号登录冒烟，全部 200（除标注"已失效"行）
curl -s -k -X POST https://172.22.1.123:19443/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"identifier":"<登录 identifier>","password":"<密码>"}'
# dev 库核对：docker exec sl-dev-postgres-1 psql -U postgres -d <dev库名> \
#   -c "select id, account, phone, role, is_active, must_change_password from users order by id"
```

**登录接口字段**：`POST /auth/login` 请求体字段是 `identifier`（`LoginCommand(String identifier, String password)`，账号/E.164 手机号/邮箱均可，服务端自动分类）——冒烟脚本写 `account` 或 `phone` 会全 401。

**+86 前缀来历**：种子迁移（V4/V13/V16）写入的是裸 11 位手机号；`V20261015100000__normalize_legacy_phone.sql` 在 2026-10-15 全局登录上线后把 `1[3-9]` 开头的 11 位裸号统一改写为 `+86` 前缀（E.164）。裸号登录仍可用（登录侧保留 legacy 裸号 fallback 查询），但库内正本与文档引用一律以 `+86` 形式为准。

**密码重置记录**：2026-12-11 dev 冒烟发现 +86 前缀账号密码不可用，已重置 +8613800138000（id=2，Rancher Zhang，OWNER）为 `123` 并激活；+861399990017（id=15）于 2026-12-12 终测重置为 `Zcode#B780x5`，作为标准无牧场 owner 验收账号保留。

## 服务内部凭据

| 用途 | 账号 | 密码 | 来源 |
|------|------|------|------|
| ai-platform 只读 DB 账号 | `ai_reader` | `b979c55d2a617883163f9866be604431` | 迁移 V20260923100000 创建（SELECT-only）；compose 默认值注入，轮换时改 `.env*` 的 `AI_DB_PASSWORD` 并 `ALTER ROLE ai_reader PASSWORD '...'` |

## Seed 密码三步验证流程

Seed 迁移中的 BCrypt hash 必须严格遵循三步验证，不可跳过：

1. **生成时验证**：生成 hash 后立即用 `bcrypt.compare(plaintext, hash)` 确认匹配（可用 `scripts/verify-seed-hash.sh`）
2. **写入迁移**：确认匹配后写入 SQL 文件，不得跨迁移复制 hash（之前的 hash 可能本身就是错的）
3. **部署后验证**：部署后用 `curl` 调用 `/auth/login` 确认真实登录成功

历史教训：V4 hash 错误 → V5 "修复" 仍然错误 → V13 复制 V5 hash 延续错误。每一步都跳过了验证。

## Flyway 迁移命名规范

新增 Flyway 迁移使用时间戳版本号，格式 `V{YYYYMMDDHHmmss}__description.sql`，避免多对话并行创建时版本号冲突。

- V1-V41 已有迁移保持原样（整数版本号），不改名
- V20260701... 及以后的新迁移用时间戳格式（Flyway 按数字排序，时间戳天然大于 41）
- 安装 pre-commit hook 防止重复版本号：`cp smart-livestock-server/scripts/check-flyway-duplicates.sh .git/hooks/pre-commit && chmod +x .git/hooks/pre-commit`

## 时序分区与数据保留

系统维护以下按月分区表：`temperature_logs`、`rumen_motility_logs`、`activity_logs`、`device_telemetry_logs`、`anomaly_scores`。

- 应用启动和每日 `02:10` 会执行 `PartitionMaintenanceService`：先把 `_default` 分区中已有月份的数据搬回对应月分区，再确保当前月和未来 2 个月分区存在。
- `_default` 分区仍残留数据时，应用日志输出 `WARN`；该分区正常状态应保持 0 行。
- 前 4 张遥测/健康分区表跟随 `DATAGEN_RETENTION_DAYS`（默认 30 天）做分区清理；`anomaly_scores` 只做分区维护，不跟随 30 天清理。
- `gps_logs` 仍为普通表并通过 `DataRetentionService` 删除 30 天前数据；分区化需要数据迁移与唯一索引改造，暂列为专项评估。
- `api_call_logs` 已有 90 天保留任务；相关查询依赖 `requested_at` 索引，暂不分区。

部署后可用 SQL 验证：

```sql
SELECT parent.relname AS table_name, child.relname AS partition_name
FROM pg_inherits inh
JOIN pg_class parent ON parent.oid = inh.inhparent
JOIN pg_class child ON child.oid = inh.inhrelid
WHERE parent.relname IN (
  'temperature_logs', 'rumen_motility_logs', 'activity_logs',
  'device_telemetry_logs', 'anomaly_scores'
)
ORDER BY parent.relname, child.relname;

SELECT COUNT(*) FROM temperature_logs_default;
```

## GPS 写入 Outbox

`TelemetryIngestionService` 不在同一事务内直接写 `gps_logs`。TRACKER 遥测会在 ingest 事务中写入 `gps_ingestion_tasks`，`GpsIngestionTaskScheduler` 每 500ms 最多处理 100 条任务；每条任务独立事务调用既有 `(device_id, recorded_at)` 幂等 upsert，成功后删除任务。

### 监控

```sql
SELECT status, count(*), max(attempts) AS max_attempts
FROM gps_ingestion_tasks
GROUP BY status;

SELECT id, device_id, recorded_at, attempts, next_attempt_at, last_error
FROM gps_ingestion_tasks
WHERE status = 'FAILED'
ORDER BY updated_at DESC;
```

- 正常稳态：`PENDING` 接近 0，`FAILED` 为 0；成功任务会被删除，不保留在表中。
- 失败日志关键字：`GPS ingestion task` / `GPS ingestion batch complete`。
- 可用环境变量调整：`GPS_INGESTION_POLL_MS`、`GPS_INGESTION_BATCH_SIZE`、`GPS_INGESTION_MAX_ATTEMPTS`、`GPS_INGESTION_RETRY_DELAY`。

### 失败恢复

排查并修复根因后，可将指定任务重置：

```sql
UPDATE gps_ingestion_tasks
SET status = 'PENDING',
    attempts = 0,
    next_attempt_at = NOW(),
    last_error = NULL
WHERE id = :taskId;
```

不要直接删除 `FAILED` 任务，除非确认该 GPS 帧允许丢弃；新到的重复 `(device_id, recorded_at)` 会自动把任务重置为 `PENDING`。

## 设备离线告警与老化（issue #126）

`DeviceOfflineAlertScheduler` 对安装中设备维护 `DEVICE_OFFLINE` 告警的完整生命周期（默认每 10 分钟一轮）：

- 静默超过 `silence-hours`（默认 2 小时，与 `DeviceRuntimeStatusReconciler` 共用阈值）开票；
- 开票按 episode 边界判重：仅当设备无任何状态的 `DEVICE_OFFLINE` 行、或 `lastSeenAt` 晚于最近一张该类行的 `createdAt`（= 上张票开立后设备上报过）才开新票；
- 静默 ≥ `needs-attention-days`（默认 7 天）→ 行就地转 `NEEDS_ON_SITE`（平台运维待办），≥ `archive-days`（默认 30 天）→ `ARCHIVED`，原因均记 `OFFLINE_AGING`；
- 设备恢复上报时，进行中票与 `NEEDS_ON_SITE` 待办一并自动解除（AUTO_RESOLVED）。

可用环境变量调整：`ALERTS_DEVICE_OFFLINE_POLL_MS`、`ALERTS_DEVICE_OFFLINE_SILENCE_HOURS`、`ALERTS_DEVICE_OFFLINE_NEEDS_ATTENTION_DAYS`、`ALERTS_DEVICE_OFFLINE_ARCHIVE_DAYS`。日志关键字：`Device offline reconciliation`（`opened`/`resolved`/`aged` 计数）。

## 前端 Live 模式连接后端

```bash
cd Mobile/mobile_app
flutter run -d chrome --dart-define=APP_MODE=live --dart-define=API_BASE_URL=https://172.22.1.123:18443/api/v1
```

## 常用命令速查

后端（smart-livestock-server/）：
```bash
./gradlew compileJava              # 编译
./gradlew test                     # 全部测试
./gradlew test --tests "*.domain.model.*"  # 领域模型单元测试
./gradlew bootRun                  # 启动（需 PostgreSQL + Redis）
docker compose up -d               # 全栈启动
```

前端（Mobile/mobile_app/）：
```bash
flutter pub get
flutter test                           # 运行所有测试
flutter analyze                        # 静态分析
flutter build web                      # 默认
./build_web.sh                         # 推荐（抑制 WASM dry-run 误报）
```
