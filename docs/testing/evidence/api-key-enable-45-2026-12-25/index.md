# #45 API KEY 启用无提示 — dev 复测留证（2026-12-25）

环境：dev https://172.22.1.123:19443 ，构建 v1.0.1-b946（origin/master），平台管理员账号登录（无租户上下文）。

| # | 截图 | 场景 | 结论 |
| --- | --- | --- | --- |
| 01 | 01-admin-page-no-dashboard.png | 「API授权管理」页初始加载 | Key 列表正常；页面无用量看板卡片（/api/v1/portal/keys/dashboard 401 被前端静默吞掉，即 QA note 4230 网络面板红叉来源） |
| 02 | 02-disable-toast.png | 对临时 Key QA45-verify-1225 执行「禁用」（确认弹窗后） | 状态变「已禁用」，底部提示条「已更新 Key 状态」在帧 |
| 03 | 03-enable-toast.png | 对同一 Key 执行「启用」（QA 原始步骤） | 状态变「生效中」，底部提示条「已更新 Key 状态」在帧——主诉"启用无提示"未复现 |

API 层实测（curl，平台管理员 token）：GET /api/v1/admin/api-keys 200；PUT /api/v1/admin/api-keys/{keyId}/status（disabled→active）均 200；POST /api/v1/admin/api-keys 创建（选租户）200；GET /api/v1/portal/keys/dashboard 401 AUTH_INVALID_TOKEN 无法识别租户（note 3582 已知限制，逐字复现 QA F12 现象）。

清理：临时 Key 已禁用后删除，列表恢复 4 把基线。
工单：issues/45（note 6034 关单评论附 verify_claims 报告 9 PASS / 0 FAIL）。test 侧复测待 test 部署授权后补充。
