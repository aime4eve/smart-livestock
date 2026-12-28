# Issue #65 / #66 修复契约与验收标准（req1 固化稿）

来源文件（以本稿为准的正本）：
- `smart-livestock-server/src/main/java/com/smartlivestock/iot/interfaces/DeviceController.java`
- `smart-livestock-server/src/main/java/com/smartlivestock/iot/interfaces/open/OpenDeviceRegisterController.java`
- `smart-livestock-server/src/main/java/com/smartlivestock/iot/application/DeviceApplicationService.java`
- `smart-livestock-server/src/main/java/com/smartlivestock/shared/common/GlobalExceptionHandler.java`
- `Mobile/mobile_app/lib/core/api/api_client.dart` / `api_exception.dart`
- `Mobile/mobile_app/lib/features/devices/presentation/widgets/device_form_sheet.dart`

---

## ① Issue #65 — 设备端点横向越权（IDOR）

### 现状（漏洞事实）

`DeviceController` 全部端点挂在 `/api/v1/farms/{farmId}/devices` 下，但 **`farmId` 路径变量在所有端点中完全未被使用**；除 `deleteDevice` 外（`DeviceApplicationService.deleteDevice` 内有 `device.getTenantId().equals(TenantContext.getCurrentTenant())` 检查，`DeviceApplicationService.java:620`），所有按 deviceId 取数的路径均无归属断言：

| # | 端点 | 现状 |
|---|------|------|
| 1 | `GET /api/v1/farms/{farmId}/devices/{deviceId}` | `getDevice(deviceId)` 无断言（`DeviceApplicationService.java:546`） |
| 2 | `PUT /api/v1/farms/{farmId}/devices/{deviceId}` | `updateDevice` 无断言（`:527`） |
| 3 | `PUT /api/v1/farms/{farmId}/devices/{deviceId}/activate` | `activateDevice` 无断言（`:379`） |
| 4 | `PUT /api/v1/farms/{farmId}/devices/{deviceId}/decommission` | `decommissionDevice` 无断言（`:596`） |
| 5 | `POST /api/v1/farms/{farmId}/devices/{deviceId}/register-platform` | `registerWithPlatform` 无断言（`:353`） |

（列表 `GET /…/devices`、健康分 `GET /{deviceId}/health`、`DELETE /{deviceId}` 三处亦应按同一规则对齐：列表已按 tenant 过滤；health 走 `DeviceHealthScoreService.calculate(deviceId)` 同样裸查；delete 已有断言可作实现范式。）

### 修复契约

- **断言规则**：`device.tenantId == TenantContext.getCurrentTenant()`，不一致 → 抛 `ApiException(RESOURCE_NOT_FOUND, "error.deviceNotFound", {deviceId})` → HTTP 404。**与 `deleteDevice` 现有语义一致：跨租户存在性不暴露，一律 404 而非 403。**
- **403/404 语义分界**：
  - 403（`AUTH_FORBIDDEN`）：仅由 `@PreAuthorize` 角色不满足（`AccessDeniedException` → `GlobalExceptionHandler.java:115` 已有映射）触发，即"知道资源存在但角色不够"。设备归属问题**不产生 403**。
  - 404（`RESOURCE_NOT_FOUND`）：deviceId 不存在 **或** 归属其他租户，两者不可区分。
- **实现位置**：断言放在 `DeviceApplicationService` 各按 id 方法内（与 `deleteDevice` 同层），Controller 不重复；`farmId` 仍不参与断言（devices 无 farm_id 列，属 tenant 级资源）——最小改动，不做 farm 归属重构。
- **顺带**：`getDeviceHealth`（`DeviceHealthScoreService`）同样必须加断言或改走已断言的取数路径；`OpenDeviceRegisterController` 走 API-Key 自注册（tenant 来自 key，`OpenDeviceRegisterController.java:96`），无 deviceId 入参，**不在 #65 范围**。

### 验收标准（#65）

- A1：租户 A 的 token 访问租户 B 设备的上述 5 个端点（+health），全部返回 404，`code=RESOURCE_NOT_FOUND`，与设备不存在时响应体一致（不可枚举）。
- A2：租户 A 访问自己租户设备，行为与修复前一致（200/204 语义不变）。
- A3：角色不足（非 OWNER/B2B_ADMIN 调写端点）仍返回 403 `AUTH_FORBIDDEN`，不受本次改动影响。
- A4：`deleteDevice` 既有断言保持不变（回归）。
- A5：新增/调整单测覆盖：跨租户 404、本租户通过、不存在 404 三分支（MockMvc 或 service 层测试）。

---

## ② Issue #66 — 重复添加 500 → 409 + 前端 l10n 展示

### 后端：约束名 → 409 映射表

现状：`registerDevice`/`updateDevice`/`findOrCreateByEui` 应用层已有 `DUPLICATE_RESOURCE` 守卫（→ `mapToHttpStatus` 里 `DUPLICATE_RESOURCE → CONFLICT`，`GlobalExceptionHandler.java:148`）。残留 500 的入口是**绕过应用层守卫的并发/直达写**触发部分唯一索引冲突，`DataIntegrityViolationException` 落入兜底 `Exception` handler → 500 `INTERNAL_ERROR`（`GlobalExceptionHandler.java:124`）。

| DB 约束/索引（正本） | 定义位置 | 触发场景 | 目标响应 |
|---|---|---|---|
| `uq_devices_code_active` | `V20260721100000__device_soft_delete_unique_indexes.sql:7`（`devices(device_code) WHERE deleted_at IS NULL`） | 并发注册同 deviceCode | 409 `DUPLICATE_RESOURCE`，msg key `error.deviceCodeDuplicate`，args=[deviceCode] |
| `uq_devices_eui_tenant` | `V20260828100000__normalize_dev_eui_lowercase.sql:28`（`devices(dev_eui, tenant_id) WHERE …`） | 同租户并发注册同 EUI | 409 `DUPLICATE_RESOURCE`，msg key `error.deviceEuiDuplicate`，args=[devEui] |
| `uq_devices_eui_global` | `V20261012100000__device_eui_global_unique.sql:11` | 跨租户并发注册同 EUI | 409 `DUPLICATE_RESOURCE`，msg key `error.deviceEuiOwnedByOtherTenant`，args=[devEui] |

实现：`GlobalExceptionHandler` 新增 `@ExceptionHandler(DataIntegrityViolationException.class)`，解析 `cause` 中的约束/索引名，按上表映射为对应 `ApiException`；未识别约束保持 500 兜底（不掩盖真实数据错误）。i18n 文案补 `messages_zh.properties` / `messages_en.properties` 双语同步（key 已存在则核对，不存在则新增）。

### 前端：ApiException → l10n 文案表

现状：`device_form_sheet.dart:156-159` 的 `catch (e)` 直接 `SnackBar(content: Text('$e'))` —— 裸露 `toString()`（违反根 AGENTS.md §4.1 与经验 #25"插件异常不得裸露"）。`ApiException` 已是 sealed 层级且 `toString()` 返回后端 message（可能是英文原文），需改按异常类型/code 映射 l10n。

| 前端异常（api_exception.dart） | 判定条件 | arb key（新增，中英同步 app_zh/app_en） | zh 文案（建议） | en 文案（建议） |
|---|---|---|---|---|
| ConflictException | `code == 'DUPLICATE_RESOURCE'` 且 message 含 deviceCodeDuplicate 语义（或后端 code 细分不可得时按 ConflictException 通用） | `deviceErrorDuplicate` | 该设备编号已存在，请勿重复添加 | This device code already exists |
| ConflictException（其他） | `code` 非 DUPLICATE_RESOURCE | `deviceErrorConflict` | 操作与当前状态冲突，请刷新后重试 | Operation conflicts with current state, please refresh and retry |
| ForbiddenException | 403 | `deviceErrorForbidden` | 无权限执行此操作 | You do not have permission for this action |
| NotFoundException | 404 | `deviceErrorNotFound` | 设备不存在或已被删除 | Device not found or deleted |
| ValidationException | 400 | `deviceErrorValidation` | 输入信息不完整或不合法 | Input is incomplete or invalid |
| ServerException / 兜底 | ≥500 / 其他 | `deviceErrorGeneric` | 操作失败，请稍后重试 | Operation failed, please try again later |

- key 命名沿用现有 `deviceXxx` 前缀驼峰风格（对照 `deviceRegisterTitle` 等）。
- 映射实现放在 `device_form_sheet.dart` 内私有方法（如 `_errorMessage(ApiException e, l10n)`），**不改 api_exception.dart 公共结构**（最小改动）；`on ApiException` 分支 + `catch` 兜底，仍要兜住非 ApiException 的异常走 `deviceErrorGeneric`。
- 三个 arb 文件改动仅 `app_zh.arb` / `app_en.arb`（`gen/` 由 `flutter gen-l10n` 生成）；提交前 `flutter gen-l10n` + `flutter analyze` 零缺失。

### 验收标准（#66）

- B1：并发/直达写触发 `uq_devices_code_active` 冲突时接口返回 409 `DUPLICATE_RESOURCE`，message 为本地化 `error.deviceCodeDuplicate` 文案（Accept-Language 双语各验一次）。
- B2：`uq_devices_eui_tenant` / `uq_devices_eui_global` 同理分别映射对应 key；未识别约束冲突仍为 500（回归）。
- B3：应用层既有守卫（主动抛 DUPLICATE_RESOURCE）行为不变。
- B4：前端重复添加设备时 SnackBar 显示 l10n 文案（zh/en 各验一次），不再出现 `Instance of …` 或英文后端原文裸串。
- B5：`flutter gen-l10n` 无缺失 key，`flutter analyze` 无新告警；后端 `./gradlew compileJava` 通过。

---

## 通用质量门禁

- 改动最小化：不重构 Controller/Service 结构、不动鉴权框架、不引入新依赖；注释英文，用户文案走 i18n 双语。
- 验证命令与结果必须随交付附上（根 AGENTS.md 红线）；后端目标测试对照基线失败集合（19 个既有失败）判断回归。
- push 前跑 `./scripts/precheck-ci.sh`，master 禁直推，走分支 → PR。
