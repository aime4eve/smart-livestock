# #110 杀进程重进仍停重设密码页 — dev web 对照留证（2026-12-25）

环境：dev https://172.22.1.123:19443 ，构建 v1.0.1-b946（origin/master）。测试账号：平台管理员经 POST /api/v1/admin/users 建的 OWNER（tenant 1，must_change_password=true；测后已停用清理）。

| # | 截图 | 场景 | 结论 |
| --- | --- | --- | --- |
| 01 | 01-login-lands-pwdchange.png | 待改密账号登录 | 直落 /me/password-change（复现原单步骤 1-2） |
| 02 | 02-reload-still-pwdchange.png | 整页刷新（杀进程的 web 等价操作） | 仍停 /me/password-change——QA 现象属实，属设计行为（token 持久化 + NIX-191 还原标志 + 路由门强制） |
| 03 | 03-after-change-enters-app.png | 页面完成改密 | 直达 /ranch 进入应用 |
| 04 | 04-after-change-reload-stays.png | 改密后再刷新 | 停留 /ranch 不锁回改密页（!52 修复复验成立） |

iOS 侧：真机受限未实测，代码推演与 web 等价（同一 _restoreSession 恢复路径；SharedPreferences 在 iOS 为 NSUserDefaults，跨进程存活），待现场复验。
工单：issues/110（note 6042 关单评论附 verify_claims 报告 3 PASS / 0 FAIL）。test 侧复测待 test 部署授权后补充。
