# 标定生命周期（T14 前端）· 设计令牌沿用声明与新增键对照表（Task 0 产物）

> **来源**：lifecycle plan v1.3（`docs/superpowers/plans/2026-12-19-calibration-lifecycle-plan.md`）Task 0 / Task 14。
> **令牌裁定**：本期前端改动为引导性 UI（徽标 / 引导条），**整表沿用 #141 已锁定设计令牌**——正本 `docs/prototypes/2026-12-18-device-static-calibration-tokens.md`（色彩 / 字号 / 间距 / 圆角 / 阴影对照表），**不新造任何令牌**。
> **本文性质**：只做①沿用声明 ②本期新增 i18n 键对照表。不改 12-18 正本。
> **文案纪律声明**：下表「原型稿值」列均为规格用语（非界面文案）；实现正本以落键后的 `Mobile/mobile_app/lib/l10n/app_zh.arb` / `app_en.arb` 为准（最终值列 = 2026-12-20 T14 落键值）。
> **补记**：Task 0 的本产出物在 P1a（T1–T13）期间未落盘；T14 执行时按 plan Task 0 要求补齐，键随 T14 一并落 arb（2026-12-20）。

---

## 一、令牌沿用声明

| 组件 | 沿用令牌（12-18 正本 §1.1 badge 变体速查） | 落点 |
| --- | --- | --- |
| 四态徽标 `.badge` | 11px w600 · padding 2px 8px · pill 999；`session`=ok-weak/ok（绿）、`stale`=amber-weak/amber（橙）、`dead`=danger-weak/danger（红）、灰档=`text-3rd`/outline | `CalibrationStatusBadge`（`lib/features/calibration/presentation/widgets/calibration_status_badge.dart`） |
| 引导条 `.badge` 提醒态 | `warning-soft`/`warning-strong`（全局 `AppColors.warningSoft` #FFF2DE / `warningStrong` #B36A16，同 TB 向导既有 `_MessageTile` 警示配色） | `CalibrationGuideBanner`（`lib/features/calibration/presentation/widgets/calibration_guide_banner.dart`） |
| 间距 / 圆角 | `AppSpacing` 4/8/12/16/24/32 全部沿用；pill 999 沿用 | 两组件 |

**四态 → 令牌映射（对应后端 `CalibrationStatusInfo.Status`）**：

| 后端状态 | 徽标档位 | foreground / background |
| --- | --- | --- |
| VALID | badge.session（绿） | `AppColors.calibrationOk` #2E7D32 / `calibrationOkWeak` #E8F5E9 |
| EXPIRED | badge.stale（橙） | `AppColors.calibrationAmber` #F59E0B / `calibrationAmberWeak` #FEF3E2 |
| INVALIDATED | badge.dead（红，#141 原型预留的失效档） | `AppColors.calibrationDanger` #D93025 / `calibrationDangerWeak` #FDECEA |
| MISSING | 灰（"从未标定" muted 口径对齐） | `AppColors.calibrationTextTertiary` #8A948A / `calibrationOutline` #DDE3DD |

**类型门控**：徽标与引导条仅在定位型设备上呈现（前端 `DeviceTypeCapabilities.supportsGps` = TRACKER/GPS/EAR_TAG；CAPSULE 不呈现）。后端 `CalibrationProperties.locating-device-types` 白名单为裁决正本，前端门控仅约束提示面。

---

## 二、新增 i18n 键对照表（T14 落键，8 个）

| 键名 | 原型稿值（规格用语，非界面文案） | 最终值 zh（arb 正本） | 最终值 en（arb 正本） | 占位符 | 挂点 |
| --- | --- | --- | --- | --- | --- |
| calibrationStatusValid | —（四态徽标为 T0 新增语义，无原型稿） | 标定有效 | Calibrated | — | 徽标四态之一 |
| calibrationStatusExpired | — | 标定已过期 | Calibration expired | — | 同上 |
| calibrationStatusInvalidated | — | 标定已失效 | Calibration invalidated | — | 同上 |
| calibrationStatusMissing | —（对齐既有 `calibrationNeverCalibrated`「从未标定」口径的紧凑形） | 未标定 | Not calibrated | — | 同上 |
| calibrationGuideStatusLabel | — | 标定状态 | Calibration status | — | TB 向导 preflight 卡行标签 |
| calibrationGuideNotIngested | —（P1-2 分流引导，plan 第三轮评审新增） | 该设备尚未入库，无法直接绑定牲畜。请先选择「{option}」完成入库，完成标定后再重新预检并绑定。 | This device is not ingested yet and cannot be bound to a livestock directly. Pick "{option}" to ingest it first, complete a calibration, then run preflight again to bind. | `{option}`（String） | TB 向导确认步、未入库分流；运行时注入 `l10n.tbWizardNoLivestock`（「暂不安装」界面名词正本，防两处漂移） |
| calibrationGuideCalibrateFirst | — | 该设备暂无有效标定记录。建议先完成设备校准，再绑定到牲畜。 | This device has no valid calibration record yet. Complete a calibration before binding it to a livestock. | — | TB 向导确认步 + 设备绑定弹窗（`_InstallDialog`） |
| calibrationGuideGoCalibrate | — | 去标定 | Go to calibration | — | 引导条按钮，跳既有路由 `AppRoute.calibration`（`/calibration`） |

**不落前端键的语义（plan T0 明示）**：`deviceCalibrationRequired` 绑定阻断文案**透出后端 i18n**（`smart-livestock-server/src/main/resources/messages_zh.properties` :69 `error.deviceCalibrationRequired`，经 `ApiException.message` → `userFacingErrorMessage` 透传），前端不重复定义。

**复用既有键（不新增）**：`tbWizardNoLivestock`（暂不安装）、`tbWizardNoLivestockNote`、`calibrationEntryTileTitle`、`AppRoute.calibration` 路由与 `device-detail-calibration-entry` 入口卡（#141 产物）。
