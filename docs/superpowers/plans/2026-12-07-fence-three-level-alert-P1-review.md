# P1 实施评审（issue #78 围栏三级告警 · 数据模型层）

- 评审对象：PR <https://github.com/aime4eve/smart-livestock/pull/214>，commit `6225e7c7`，分支 `feat/fence-three-level-alert`（base `master` `a08ed8ff`）
- 规模：55 files，+3883 / −15；状态 OPEN / MERGEABLE / 无 review decision / GitHub 零 check（CI 已迁 GitLab，见 L5）
- 结论：**通过（无阻断项）** — 数据模型与回填质量高；编译、单测、迁移 IT 均已实际验证通过；附 2 个 medium 建议（M1/M2）与若干 low，建议在 P1 或紧随修复合入。

---

## 〇、验证执行记录（本评审实际运行，非采信作者自述）

| 命令 | 结果 |
| --- | --- |
| `./gradlew compileJava compileTestJava`（PR head 6225e7c7 worktree） | BUILD SUCCESSFUL（仅 2 条既有 dep-ann 警告，非本 PR 引入） |
| `./gradlew test --tests 'FenceControllerTest' --tests 'FenceSiteMigrationIT'` | BUILD SUCCESSFUL；`FenceControllerTest` 15/15 通过；`FenceSiteMigrationIT` 本机 `skipped=1`（Mac 无 Docker） |
| `./scripts/remote-integration-test.sh --target FenceSiteMigrationIT`（123 testbed Docker） | BUILD SUCCESSFUL；`FenceSiteMigrationIT` `tests=1 skipped=0 failures=0 errors=0`，hostname `vm-172-22-1-123` —— **回填迁移在全新 Docker Postgres 上真实跑通** |

> 说明：本机无 Docker，`FenceSiteMigrationIT` 本地必然 skip；经 `remote-integration-test.sh --target`（P-R1 已修，`--target` 清空 exclude）在 123 上实测跑通，结论基于实测 XML 而非作者陈述。

---

## 一、迁移逐文件核对（5 个 Flyway 迁移 + 1 个 Java 迁移）

| 迁移 | 判定 | 说明 |
| --- | --- | --- |
| `V20261207100000__fence_sites_hierarchy.sql` | ✅ | `sites` + `farms.alert_mode`（`LEGACY`/`THREE_LEVEL` CHECK）；`uq_sites_id_farm ON sites(id,farm_id)` 正确作为复合 FK 锚点；`uq_sites_farm_name` 部分唯一 |
| `V20261207100100__fence_site_columns.sql` | ✅ | `fences.site_id`/`alert_on_exit`、`livestock.site_id` 先可空，避免存量 NULL 中断链 |
| `V20261207100200__fence_site_backfill.sql` | ✅ | 每场兜底 site（截断 97 + `#n` 去重 = spec S5 已落实）；每 ACTIVE boundary 一个 site；DISABLED boundary/sub 归兜底（= 计划 L1 已落实） |
| `V20261207100201__FenceSiteBackfill.java` | ✅ | JTS 局部投影（`GeometryFactory SRID 0`）做 sub→最小包含 boundary + livestock 7/30 天回填；`vertices` 按 `{latitude,longitude}` 解析（dev 8 个 fence 实测全部此格式） |
| `V20261207100300__fence_site_constraints.sql` | ✅ | 复合 FK `(site_id,farm_id)→sites(id,farm_id)` 落地同场约束；`uq_fences_site_boundary`；`uq_alerts_active_episode` 部分唯一（`status='ACTIVE' AND phase IS NOT NULL`） |
| `V20261207100400__fence_quality_feedback.sql` | ✅ | 三张质量/反馈表；`details` JSONB；幂等唯一约束齐备 |

---

## 二、实体 / 映射 / DTO 核对

- 实体与迁移列类型对齐（AGENTS §5b.4）：`DeviceGpsQualityJpaEntity.details` 带 `@Column(columnDefinition="jsonb")` + `@ColumnTransformer(write="?::jsonb")`；`e_p50_m/e_p95_m` = `NUMERIC(8,2)`、`snr_median` = `NUMERIC(4,1)` 与 DDL 一致；`last_pushed_at TIMESTAMPTZ → Instant` 一致。
- 4 个既有 mapper（`AlertMapper`/`FenceMapper`/`LivestockMapper`/`FarmMapper`）双向补齐新字段，无漏映射。
- `FenceDto.isSmallFence()` 实现 `R=2A/P`、`small = D>=R`（spec D2），暴露 `smallFence`/`approachUsable`；`AlertDto` 增 `phase`/`alertConfidence`/`qualitySource`；`LivestockDto` 增 `siteId`/`siteName`；`DeviceQualityDto` 用 `deviceQualityConfidence`（与 `alertConfidence` 区分）。
- `FenceControllerTest` 仅适配新 `FenceDto` 构造器，无弱化断言。

---

## 三、问题清单

### M1（中）`latestFix` 的 30 天 gps_logs 回退分支未被必跑 IT 覆盖

- `FenceSiteMigrationIT` 里所有牲畜 `last_position_at=now()`（7 天新鲜），全走 7 天路径，从不触发 `V20261207100201__FenceSiteBackfill.java:166-171` 的 `installations JOIN gps_logs` 回退查询；该查询只在 opt-in 的 `FenceSiteMigrationSnapshotIT`（依赖真实 dev dump）才可能覆盖。
- 建议：给 `FenceSiteMigrationIT` 加一个 `last_position_at IS NULL`（或 30 天前）的牲畜 fixture，并在 `gps_logs`/`installations` 造一条非 `MANUAL_IMPORT` fix，断言落到正确 site。

### M2（中）`device_gps_quality.sample_count`/`rest_sample_count` 缺实体默认值

- DDL `NOT NULL DEFAULT 0`，但 `DeviceGpsQualityJpaEntity`/`DeviceGpsQuality` 的 `Integer sampleCount/restSampleCount` 无默认值，mapper 原样拷贝。P4 首次写入若未 set，Hibernate 插入显式 `NULL` → NOT NULL 违反。
- 建议：字段初始化 `= 0`（或 mapper 兜底 `null→0`）。潜伏缺陷，趁 P1 修成本最低。

### L1（低）快照脚本库名硬编码待确认

- `scripts/fence-site-migration-snapshot-check.sh:17` 硬编码 `pg_dump -d smart_livestock`；本会话 dev 查询用 `$POSTGRES_DB` 环境变量，库名未与该脚本比对。

### L2（低）Java 回填存在 N+1 查询

- `assignLivestock` 对每头「7 天无新鲜位置」的牲畜单独查 `latestFix`；dev/test 牲畜量小可接受，86/223 大表耗时需留意（计划 P1-T9 已覆盖，记录即可）。

### L3（低）Testcontainers 镜像版本未与生产对齐

- `FenceSiteMigrationIT`/`SnapshotIT` 用 `postgres:16-alpine`；本次 SQL 均为标准 DDL，跨版本风险低，但生产/dev 实际 PG 大版本应核对一次。

### L4（低·流程）迁移 IT 在 GitLab 流水线里会被 skip，仅靠手工远程命令兜底

- `smart-livestock-server/.gitlab-ci.yml` 的 `test` job 是 `eclipse-temurin:17-jdk` + `services: postgres:16, redis:7`，无 docker:dind / `DOCKER_HOST`，`FenceSiteMigrationIT` 会被 `disabledWithoutDocker` skip。当前唯一跑通路径是 `remote-integration-test.sh --target`（已实测可用）。
- 建议：给 GitLab `test` job 增加 docker:dind 服务（或新增一个 migration-test job），让该 IT 入常绿自动门禁，避免「靠纪律跑手工命令」退化为形同虚设。

### L5（低·流程）GitHub 零 check 是预期，需确认 GitLab 侧已跑流水线

- GitHub Actions 已由 #213（`f90eca28`/`24afb016`）移除；真正门禁在 GitLab（根 `.gitlab-ci.yml` 为 sandbox stub + `mr_gates.py`，后端真流水线在 `smart-livestock-server/.gitlab-ci.yml`）。请确认本分支已同步 GitLab 并跑通 `build`/`test` 两阶段。

---

## 四、做得好

- 迁移拆「可空列 → 回填 → NOT NULL/复合 FK」三段，存量库不因 NULL 中断 Flyway 链。
- 复合 FK `(site_id,farm_id)` 用 `uq_sites_id_farm` 正确锚定，真正落地同场约束（spec H4/N6 根治）。
- 回填覆盖此前评审点名的边界：DISABLED boundary→兜底、同名 boundary→`#n` 去重 + 截断、sub 用 JTS 找最小包含 boundary、无 boundary 农场全兜底。
- `P-R1` 修复正确落地（`remote-integration-test.sh:52`）。
- IT 夹具设计覆盖同名 boundary / DISABLED / sub 内外 / 无 boundary 农场 / 牲畜内外，断言精确到「两个同名 boundary 得到不同 site」。

---

## 五、结论

数据模型层实现质量高，编译、单测、迁移 IT 均经本人实测通过，**无阻断项**。建议：

1. **M1/M2** 在 P1 或紧随的修复合入（补 gps_logs 回退夹具 + `sample_count/rest_sample_count` 默认值）。
2. **L4** 评估是否给 GitLab test job 加 dind，让迁移 IT 自动常绿（当前仅手工远程命令兜底）。
3. **L5** 确认 GitLab 流水线已对本分支跑绿。
4. L1–L3 记录在案，不阻断。

> 注：本文档为代码评审，非操作指引；文中 `sample_count`、`FenceSiteMigrationIT` 等为代码标识符/类名，非界面文案。
