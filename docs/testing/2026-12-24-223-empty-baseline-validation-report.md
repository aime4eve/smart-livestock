# 2026-12-24 · 223 空库交付基线端到端验证报告（TODO #35 / MR !132）

> 环境：`hkt@172.17.10.223`（hostname chanel，ONPREM 离线验证机），项目名 `sl-onprem-empty`，
> 发布包 `smart-livestock-market-beta-944.tar.gz`（md5 `cb157f53df8baefbdac2c2307273deab`，123 构建）。
> 旧栈 `fresh-onprem-20261210` 已 down（卷保留回滚）。链路：Mac →（ProxyJump agentic@172.22.1.123）→ 223。

## 结论

**TC-O-01 / TC-O-01b / TC-O-01c / TC-O-03 / TC-O-04 五项实测通过**，空库交付闭环（安装 → 清库 → 瓦片 → 登记 → 签发 → 导入 → SUPER_ADMIN 诞生 → 强制改密 → 业务恢复）全通。
**但 944 包系陈旧构建**（两处包内文件与分支不符），正式交付前必须从分支 tip 重建并复测 01b/01c 两项。共发现并修复 2 个分支侧缺陷、登记 2 个包构建问题、1 个 issuer 使用坑。

## 证据链（实际执行）

| 步骤 | 命令/凭据 | 结果 |
| --- | --- | --- |
| 离线安装 | `install-release.sh`（preflight 修正 RELEASE_VERSION beta→944 后） | 26/26 healthy |
| 清库 | 包内脚本为旧 101 行版 → 换主树 182 行收敛版重跑 | users=0、业务表 0 行、租户 1 `Default`、瓦片 Worker Key 唯一 |
| 瓦片 | §9.5 自动导入死锁 → 手工 `docker cp` + restart | `GET /tiles/13/6665/3426.png` → 200 |
| 登记 | `GET /api/v1/admin/deployment-license/enrollment` | installationId `75a70f87-…`、fingerprint `c7b3fea0…` |
| 签发 | issuer（本地 127.0.0.1:8500，keyId `sl-license-2026q3`） | licenseId `95109620-b78a-4df5-9780-ccc653daa321`，ACTIVE/PREMIUM，issuedAt 2026-12-24T03:30:00Z |
| 导入 | `POST /api/v1/admin/deployment-license?tenantId=1&confirm=true`（multipart file+confirm） | `runtimeStatus=VALID`；订阅 trial/basic → active/premium（expires 2027-12-24） |
| 管理员 | 导入即诞生（payload 带 adminPhone+hash） | users id=7、role SUPER_ADMIN、`must_change_password=t` |
| 登录 | `POST /api/v1/auth/login`（identifier=13900000001 + 一次性密码，凭据文件随签发生成） | 200 + JWT（role SUPER_ADMIN）；证书原始 `$2b$12` hash 直接可用（Spring Security 6.3 兼容） |
| 强制改密守卫 | 改密前 `GET /api/v1/farms` | 403 PASSWORD_CHANGE_REQUIRED |
| 改密 | `PUT /api/v1/me/password`（oldPassword/newPassword） | 200 |
| 业务恢复 | 改密后 `GET /api/v1/farms` | 200 |

## 发现与处置

1. **[分支缺陷·已修] 空库脚本误删订阅骨架行**：`subscriptions` 整表清空后，ACTIVE 首签导入在 DeploymentLicenseApplicationService 的 mapSubscription 步骤经 CommerceLicenseAdapter.loadSubscription 抛 `SUBSCRIPTION_NOT_FOUND`（TRIAL 路径 create-if-absent、ACTIVE 路径要求行已存在，设计 §9 映射）。修复：`smart-livestock-server/scripts/empty-baseline.sql` 末尾幂等重建租户 1 订阅骨架行（V6 种子形态 trial/basic）——同 tenant 1 本身一样属部署骨架而非 demo 数据。223 现场以同形 INSERT 实证：导入立即转 VALID。
2. **[分支缺陷·已修] §9.5 瓦片导入死锁**：全新 tileserver-data volume 无 config.json → tileserver-gl 崩溃循环（restarts=9）→ `docker cp` 对 restarting 容器报 `Container … is restarting`。dev 未暴露是旧 volume 已有 config。修复：`install-release.sh` §9.5 改为 stop → cp（stopped 容器可 cp）→ start → 清 `._*` → restart。
3. **[包构建问题·已重建复测] 944 包构建树陈旧**：包内 empty-baseline.sql 为旧 101 行静态版（主树收敛版已合入）——构建树同步滞后所致。另一现象 RELEASE_VERSION=beta 系**继承旧栈 `.env.release` 所致**（包内只放 example + RELEASE_VERSION 文件，preflight 正确拦截），非包缺陷。处置：master tip（d1e40ab8）重建 945 包复测通过，见下节。
4. **[issuer 使用坑·登记] 签发时间按 UTC**：`parse_issue_form` 朴素时间串经 `canonical_instant` 直接按 UTC 解析（`license-issuer/app/canonical.py:45`），填本地时间会造出未来 issuedAt → 导入端 `not valid yet` → 报 `LICENSE_INVALID`。本次首签即踩中（本地 10:30 填成 10:30Z，比 223 时钟晚 7 小时）。排查路径：本地 sha256/签名自验通过 + `Ed25519LicenseVerifier.java:107` 定位 + `date -u` 对表。后续可给 issuer 表单加 UTC 提示（挂账，未改）。
5. **[排障记录] 导入拒绝不落库**：拒绝路径的审计写入（writeEvent / persistRejected）与业务异常同事务回滚，`deployment_license_events` 查不到 IMPORT_REJECTED——排障时别指望事件表，直接本地复现验证管线。

## 遗留

- [x] MR !134 合并（2026-12-24 d1e40ab8，含两处脚本修复）
- [x] 945 重建包复测（2026-12-24，见下节，零人工干预全过）
- [x] issuer 表单 UTC 提示（2026-12-24 MR !136：时间字段下加坑说明 + 实时 UTC 时钟；pytest 54 绿）
- [x] 旧栈 `sl-onprem-fresh-20261210` 4 卷处置（2026-12-24 用户授权：删除前 pg_dump 最终快照 1.1M 入加密镜像 `fresh-20261210-final.sql.gz`；更早 `smart-livestock-release_*` 4 卷保留未动）
- [x] 更早原始栈 `smart-livestock-release_*` 4 卷处置（2026-12-25 用户授权：删除前 pg_dump 最终快照 2.3M 入加密镜像 `release-893-final.sql.gz`，120 表含原始授权与旧 installationId `c2ba94b9…`；tileserver/behavior-models/exports 经核实无独有数据。至此 223 仅剩现役 `sl-onprem-empty_*` 4 卷，893 栈重建 = dump 导入 + `smart-livestock-market-beta-893` 目录）
- [x] 加密镜像补录 945 现役凭据（`hosts/223/sl-onprem-empty-945-credentials.md`：installationId `2131f33e…` / licenseId `30e31f42…` / 管理员 `13900000001` / env 副本 / 授权文件导出；管理员明文密码不入镜像，兜底 `reset-admin-password.sh`）

## 945 重建包复测（2026-12-24 下午，零人工干预）

master tip（d1e40ab8）在 123 重建：前端 Mac 构建（main.dart.js md5 `4714d42f…` 与本地/test 一致）+ 服务端树同步（排除瓦片/构建缓存）+ `--version 945 --skip-web` → 包 2.3G md5 `5697421b…`（tar 内 empty-baseline.sql 198 行、RELEASE_VERSION 945、16 mbtiles）。123→223 直传 md5 对账 → `down -v` 拆 944 栈 → 解包复用 env（预改 RELEASE_VERSION=945）+ 证书 → `MIN_MEM_GB=15 MIN_DISK_GB=50 SMARTLIVESTOCK_EMPTY_BASELINE=true ./install-release.sh`：

| 复测项 | 结果 |
| --- | --- |
| §9.5 瓦片自动导入（修复回归） | `[OK] tiles loaded into tileserver (787M)`，tileserver healthy，区域路由 200 |
| §10.5 空库清理（198 行版） | users=0、租户 `Default`、瓦片 Worker Key 唯一、**订阅骨架行 trial/basic 在位** |
| ACTIVE 首签导入（修复回归） | 一次通过 `VALID`（licenseId `30e31f42-…`，ACTIVE/PREMIUM，至 2027-12-24），无任何 DB 手工干预 |
| SUPER_ADMIN 闭环 | 一次性密码登录 200 → 业务 403 守卫 → 改密 200 → 业务 200；订阅映射 active/premium；前端 md5 双验一致 |

备注：preflight 内存/磁盘门槛新版默认 16/100G，223 实况 15G/59G 按 #23 惯例 `df -h` 核实后覆盖；verify-release-bundle 2 条 FAIL = 继承宿主 TLS 证书被扫出（预期，同 12-10 经验）。
