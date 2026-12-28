# v1.0.1-b922 TestFlight 发布记录

> 日期：2026-12-21。发布号由用户拍板：**v1.0.1-b922**（majorVersion=1.0.1 + release.number=922 现状组合，零改动）。
> 前置：QA 正式验收通过（`docs/testing/2026-12-21-b938-qa-acceptance-report.md`，A5 经 !129 v2 返工复验翻绿）。

## 版本信息

| 项 | 值 |
|---|---|
| 显示名 | BoviScout |
| 版本号（ShortVersion） | 1.0.1 |
| 构建号（Build / CFBundleVersion） | 922 |
| Bundle ID | com.hktlora.smartlivestock |
| ASC App ID | 6823242130 |
| 连接环境 | test（`https://livestock.hkttech.cn/api/v1`，构建脚本内置 test 环境 dart-define） |
| 归档基线 | master `39eaa796`（含 !126/!127/!128/!129 + farm 8 时区修正，QA 验收同一基线） |

## 构建与上传

| 步骤 | 结果 |
|---|---|
| flutter build ipa（archive，team QQC56X32GR） | ✅ `build/ios/archive/Runner.xcarchive`（225.0MB），归档 Info.plist 核对 = BoviScout / 1.0.1 / 922 / com.hktlora.smartlivestock |
| 导出 + 上传 ASC | ✅ `xcodebuild -exportArchive`（app-store-connect, destination=upload, automatic signing）→ `Uploading "BoviScout.ipa" is complete` → `Upload succeeded`（19:04:29 本地）→ `** EXPORT SUCCEEDED **` |
| 上传认证 | ASC API 密钥通道（Key ID + Issuer 三参；凭据不写入本记录） |
| 备注 | 一条非阻断警告：`exportArchive Upload Symbols Failed`（objective_c.framework 缺 dSYM，Flutter 常见；不影响上传与处理） |

**首轮失败与重跑**（记录在案）：`build_appstore.sh test --upload` 首轮导出报「No signing certificate "iOS Distribution" found / No Accounts」——根因 = `ASC_KEY_ID` 环境变量未传入该后台 shell 的 `AUTH_ARGS`，export/upload 走了 Xcode GUI 会话路径而本机无会话；归档完好，补认证三参直接重跑 `xcodebuild -exportArchive … destination=upload` 即上传成功。

## ASC 处理状态

| 时间（本地） | 状态 |
|---|---|
| 19:04 | 上传完成，进入 Apple 处理队列（`Uploaded package is processing`） |
| 19:05:33 | ASC 收到构建（uploaded 2026-12-21T03:05:33-08:00），build id `b3c4ef32-b5ee-4b34-abf3-0c3abc07427b` |
| 19:07:53 | **`processingState=VALID`**（约 2 分钟处理完成，expired=false） |

- 内部测试组「内部测试」：`hasAccessToAllBuilds=true` → 922 自动可见（无需手动关联）。
- 外部测试组：现含 3 个旧构建、不含 922——外部测试需在 ASC 网页手动加构建并提交外部审核（如需要）。
- 查询口径：`GET /v1/builds?filter[app]=6823242130&sort=-uploadedDate`，筛 `version=922`（`/tmp/qa-b938/asc-status.mjs`；ES256 JWT 用 Node crypto `dsaEncoding: 'ieee-p1363'`；坑：`page[limit]` 在该端点被拒 400）。

## What to Test 文稿（纯 ASCII，交用户网页粘贴）

> ASC 网页表单会拒非 ASCII（b919 实证），本稿纯 ASCII；界面名词对 `app_en.arb` 全值（Edit safety boundary / Safety boundary · drag vertices / Search by name or last 6 chars of EUI / Device Calibration）。

文件：`/tmp/qa-b938/whatsnew-b922-ascii.txt`（临时，全文如下）

```
BoviScout v1.0.1 (922) - TestFlight notes (ASCII only)

What to test:
- Fence alert areas: "Edit safety boundary" now supports dragging
  polygon vertices on touch devices (iPhone/iPad). The polygon should
  reshape and the map must stay still while dragging. Save with
  "Save & revalidate".
- Device Calibration: the device picker gained a search box
  ("Search by name or last 6 chars of EUI"). Searching by the last
  6 chars of an EUI (e.g. 0fb992) narrows the list to the matching
  device. Devices with an in-progress calibration session show an
  amber "session in progress" pill.
- Map marker colors: livestock inside fence areas no longer show a
  false red alert fill. Device-offline and link-quality alerts no
  longer tint the health channel; clinical alerts keep their colors.
- Farm tile source fix: farms registered with a China timezone now
  load AMap tiles (previously blank tiles via OSM fallback).

Known limitations (not bugs):
- Untracked hardware without calibration uses a conservative 50 m
  static-error fallback until calibrated.
- Device 512-style prolonged offline devices show MISSING semantics.
- Binding guidance is advisory only (enforcement flag is off).
```

## 冒烟结果（TestFlight 构建安装后）

**用户 2026-12-21 确认：冒烟通过**（登录→牧场页→校准总览→设备详情→「编辑安全边界」触摸拖动顶点等主旅程在 TestFlight 安装包上可用）。发布收口。

## 处理终态

**VALID**（2026-12-21 19:07:53 本地）——`build id=b3c4ef32-b5ee-4b34-abf3-0c3abc07427b version=922 uploaded=2026-12-21T03:05:33-08:00 state=VALID expired=false`。TestFlight 上 1.0.1 (922) 已可测试（内部测试组自动可见）；What to Test 说明待用户网页粘贴。
