# TLS 证书部署与信任（86 / 223）

> 适用：本地 CA 自签模式的 beta 环境（86 hermes / 223 chanel）。
> 公信 CA 证书的替换流程见 `release-deployment-playbook.md` §6。

> **浏览器报“不安全”时按此顺序排查**：
> ① 地址必须用证书 SAN 里的 IP（`https://172.17.10.86` / `.223`），不能用主机名；
> ② 根证书是否在**本地计算机**的受信任根（§4，Windows 双击向导默认装到当前用户，是头号坑）；
> ③ Windows 下 Chrome 正常而 Edge 仍报错 → 吊销检查（§4“Windows 专用”节）；
> ④ 其它症状对照 §6 排障表。证书错误时浏览器会忽略 HSTS，不会把错误固化。

## 1. 证书体系现状

| 项 | 值 |
|---|---|
| 叶子证书 | `CN=livestock-beta`，SAN = `IP:172.17.10.86`、`IP:172.17.10.223` |
| 根 CA | `CN=NIX184 Local Dev CA`（自签，`basicConstraints: CA:TRUE`） |
| 叶子有效期 | 2026-09-05 → 2028-12-08 |
| 根 CA 有效期 | 2026-09-05 → 2036-09-02 |
| 根 CA 证书指纹 | SHA-256（DER）`1E:89:FE:00:8E:99:99:B7:F7:C7:4E:C7:8C:F8:BD:96:CC:94:35:4A:F0:0A:EA:6F:90:FD:5E:C0:24:74:B4:CC`；SHA-1（Windows 显示）`F9:A9:43:AD:A1:1D:36:40:16:9F:C8:BC:7A:3C:21:33:75:D6:87:FA` |
| 根 CA PEM 文件 sha256 | `f2a5e7a9ce8f68728d19c2bcf376d19c14b011675032dd8f28761b388f8cf1e3`（`shasum -a 256` 校验文件传输完整性，非证书指纹） |
| 服务端文件 | `release/secrets/certs/fullchain.pem`（叶子+CA）、`release/secrets/certs/privkey.pem` |

仓库只收录**公开的根证书**，用于客户端信任导入：

| 文件 | 用途 |
|---|---|
| `docs/deployment/certs/livestock-internal-root-ca.crt` | PEM，macOS / Linux 导入 |
| `docs/deployment/certs/livestock-internal-root-ca.cer` | DER，Windows 双击导入 |

**私钥（privkey.pem、CA 私钥）只在目标机 `~/.ssl-private/` 或旧版本目录，权限 600，绝不入仓库。**

## 2. 部署到 86 / 223（升级时继承证书）

发布包**不携带**证书与 `secrets/`，升级时从旧版本目录继承（892 升级已按此流程验证）：

```bash
OLD=~/smart-livestock-market-beta-<旧版本>
NEW=~/smart-livestock-market-beta-<新版本>

mkdir -p "$NEW/release/secrets/certs"
cp "$OLD/release/secrets/certs/"* "$NEW/release/secrets/certs/"
chmod 600 "$NEW/release/secrets/certs/privkey.pem"
```

校验（已继承证书后执行）：

```bash
cd "$NEW" && bash release/scripts/verify-release-bundle.sh .
```

期望 **11/13**：仅 `private-key material present` 与 `*.pem found` 两条 FAIL 属预期；
`SHA256SUMS`、compose 完整性、`DATAGEN_ENABLED=false` 等其余项必须 PASS。

生效：`install-release.sh` 已执行 `up -d`，一般无需单独 restart；若只换证书文件：

```bash
cd "$NEW/release"
docker compose --env-file .env.release -f docker-compose.release.yml restart nginx
```

服务器侧验证（在目标机或能访问 443 的机器）：

```bash
echo | openssl s_client -connect 172.17.10.86:443 -servername 172.17.10.86 2>/dev/null \
  | grep -E "subject=|Verify return code"
curl -sI https://172.17.10.86/ | grep -iE "^(HTTP|strict-transport|x-frame|x-content|referrer)"
```

期望：`subject=/CN=livestock-beta`；客户端已信任根 CA 时 `Verify return code: 0 (ok)`，
未信任时为 `num=19:self signed certificate in certificate chain`（走 §4 装根证书）；
HTTP 200 且带 `Strict-Transport-Security`、`X-Frame-Options`、`X-Content-Type-Options`、`Referrer-Policy`。

## 3. 新机器 / 新环境的证书签发

`release/scripts/gen-tls-cert.sh` 支持三种方式（详见 playbook §6）：

```bash
# 快速自签（仅临时起服）
bash scripts/gen-tls-cert.sh --out secrets/certs
# 本地 CA 模式：建 CA 并签发（SAN 必须覆盖实际访问的 IP/域名）
bash scripts/gen-tls-cert.sh --out secrets/certs --create-ca \
  --san IP:172.17.10.86 --san IP:172.17.10.223
# 用已有 CA 签发
bash scripts/gen-tls-cert.sh --out secrets/certs \
  --ca-cert ca.crt --ca-key ca.key --san IP:172.17.10.223
```

- 用 `--san` 显式声明访问地址；**用 IP 访问时必须写 `IP:x.x.x.x`**，否则浏览器报名称不匹配。
- 签完重启 nginx 生效；一张证书可以同时覆盖 86 与 223（SAN 并列），也可两机各签一张。

## 4. 客户端信任（浏览器）

每台需要访问的终端各装一次根 CA；**只装叶子证书无效**。

### macOS（用户域，免 sudo，Chromium/Safari 立即生效）

```bash
security add-trusted-cert -r trustRoot \
  -k ~/Library/Keychains/login.keychain-db \
  docs/deployment/certs/livestock-internal-root-ca.crt
```

系统域（对后台服务/所有用户生效，需 sudo）：

```bash
sudo security add-trusted-cert -d -r trustRoot \
  -k /Library/Keychains/System.keychain \
  docs/deployment/certs/livestock-internal-root-ca.crt
```

### Windows

> **最常见的坑**：直接双击 `.cer` 走“安装证书”向导时，默认位置是**当前用户**；
> Chrome/Edge 校验证书链读的是**本地计算机**的“受信任的根证书颁发机构”。
> 装在当前用户里会出现“向导提示安装成功，浏览器仍报不安全”。必须按下述任一种方式装到本地计算机。

方式 A：**certlm.msc**（需管理员）

1. `Win+R` → **certlm.msc** → **受信任的根证书颁发机构 → 证书**
2. 右键 → **所有任务 → 导入** → 选择 `.cer`（certlm.msc 本身就是本地计算机存储，无需再选位置）

方式 B：管理员 PowerShell（推荐，可脚本化）

```powershell
Import-Certificate -FilePath .\livestock-internal-root-ca.cer `
  -CertStoreLocation Cert:\LocalMachine\Root
```

方式 C：只有 PEM 文本时，先转 DER 再 install：

```powershell
$pem = Get-Content .\livestock-internal-root-ca.crt -Raw
$b64 = ($pem -replace '-----(BEGIN|END) CERTIFICATE-----','' -replace '\s','')
[IO.File]::WriteAllBytes("$env:TEMP\livestock-ca.cer", [Convert]::FromBase64String($b64))
certutil -addstore -f Root "$env:TEMP\livestock-ca.cer"
```

装完必须核验（三种方式都要看到这个指纹）：

```powershell
Get-ChildItem Cert:\LocalMachine\Root |
  Where-Object { $_.Subject -like '*NIX184*' } |
  Format-List Subject, Thumbprint, NotAfter
```

期望：`Thumbprint = F9A943ADA11D3640169FC8BC7A3C213375D687FA`、`NotAfter = 2036/9/2`。
若 `CurrentUser` 有、`LocalMachine` 没有，说明装错了存储，按方式 A/B 重装。

系统级验证（Windows 10/11 自带 curl）：

```powershell
curl.exe --ssl-no-revoke -sI https://172.17.10.86/
```

`--ssl-no-revoke` 只绕过 schannel 的吊销检查（见 §6），链验证照常执行；
返回 `HTTP/1.1 200` 即证明根证书已受信、TLS 正常。

### Linux

```bash
sudo cp livestock-internal-root-ca.crt /usr/local/share/ca-certificates/
sudo update-ca-certificates
```

Chrome/Edge 使用系统信任库；Firefox 需在其“证书机构”中单独导入。

### 验证

```bash
security verify-cert -c /tmp/leaf.pem -p ssl   # macOS：certificate verification successful
curl -sI https://172.17.10.86/ | head -1       # 不带 -k 也是 200
```

浏览器刷新后地址栏出现锁形；仍显示旧警告时彻底退出浏览器（`chrome://restart`）。

### Windows 专用：Edge 仍报“不安全”而 Chrome 正常（吊销检查）

**现象**：同一台 Windows 机器，Chrome 锁标正常，Edge 仍提示“不安全”/连接被拦；
命令行 `curl.exe -sI https://172.17.10.86/` 报：

```
curl: (35) schannel: next InitializeSecurityContext failed:
CRYPT_E_NO_REVOCATION_CHECK (0x80092012) - 吊销功能无法检查证书是否吊销。
```

**原因**：叶子证书的扩展里没有 CRL Distribution Points / OCSP 地址（自建 CA 尚未发布 CRL）。
Chrome 对“无法检查吊销状态”**软失败**放行；Edge 采用 Windows 校验策略，**硬失败**拒绝。
这不是证书未受信——根证书已装对（§4 Windows 核验通过）也仍会如此。

**临时修复（逐台，写当前用户，普通权限即可）**：

```powershell
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Internet Settings" /v CertificateRevocation /t REG_DWORD /d 0 /f
```

随后**彻底重启 Edge**（地址栏 `edge://restart`，或任务管理器结束全部 **msedge.exe**），
再访问 `https://172.17.10.86` 即正常。

等价 GUI：`Win+R` → **inetcpl.cpl** → **高级** → **安全** 组 → 取消勾选 **检查服务器证书吊销**
（Win10 精简版/组策略定制版可能隐藏该项，用上面的注册表方式）。

> 该开关关闭本机所有浏览器（含 IE/Edge）的吊销检查，属安全降级，仅适用于内网 beta 客户端；
> 客户环境不建议。**根治**：由 CA 发布 CRL + 叶子证书加 **crlDistributionPoints** +
> nginx 提供 CRL 文件（需重新打包发布，列入后续版本，届时补本文档操作步骤）。

## 5. 轮换与到期

| 事件 | 动作 |
|---|---|
| 叶子证书 2028-12-08 到期 | 用同一 CA 重签（§3 方式），替换 **fullchain.pem**/**privkey.pem**，重启 nginx；客户端无需重装 |
| 根 CA 2036-09-02 到期 / 换 CA | 重签叶子 + 所有客户端重新安装新根证书；旧根不要提前删除 |
| 换机/换 IP | 重签时更新 `--san` 覆盖新地址；两台机器都要同步 |
| 回滚 | 旧版本目录里保留 env/certs，`down` 新栈后旧目录 `up -d` 即回滚 |

升级到新版本目录时**不会自动同步证书**——证书从旧目录继承（§2）；手动改证书后要确认两台机器都替换。

## 6. 排障

| 症状 | 原因 / 处理 |
|---|---|
| 地址栏“不安全” | 客户端未信任根 CA（§4）；不是链路明文；Windows 上先确认根证书在 `LocalMachine` 而非 `CurrentUser` |
| Edge 报“不安全”而 Chrome 正常 | 吊销检查缺失（无 CRL/OCSP），Edge 硬失败；按 §4“Windows 专用”处理 |
| `CRYPT_E_NO_REVOCATION_CHECK (0x80092012)` | 同上；临时用 `curl --ssl-no-revoke`，根治为发布 CRL |
| Windows 向导提示“安装成功”但浏览器仍不安全 | 装进了“当前用户”；按 §4 方式 A/B 重装到“本地计算机”，并核对 SHA-1 指纹 `F9A9 43AD A11D 3640 169F C8BC 7A3C 2133 75D6 87FA` |
| `ERR_CERT_AUTHORITY_INVALID` | 同上；或导入的是叶子证书而非根 CA |
| 名称不匹配 `ERR_CERT_COMMON_NAME_INVALID` | SAN 缺实际访问地址，重签补 `IP:` |
| `Verify return code: 19` | 本地未信任自签根（装根证书后再验） |
| HSTS 头缺失 | 检查 **nginx.release.conf** 各处 `add_header`：4 个 location 写了 `add_header` 时会覆盖外层，需各自带全量头部 |
| http 访问不跳转 | 80 server 块必须 `return 301 https://...`；当前两台均已 301 |

## 7. 安全须知

- 本 CA **仅用于我方 beta 演示环境**；客户环境交付走公信 CA（playbook §6）。
- 不要用“忽略证书校验”的客户端配置做全局降级。
- Edge 的 `CertificateRevocation=0` 只是内网 beta 客户端临时开关，**不得作为交付方案**；
  正式交付要么发布 CRL，要么使用公信 CA。
- 证书错误时浏览器会忽略 HSTS 头（RFC 6797），因此不会把自签错误“固化”成访问障碍。
