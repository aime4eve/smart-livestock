# TLS 证书部署与信任（86 / 223）

> 适用：本地 CA 自签模式的 beta 环境（86 hermes / 223 chanel）。
> 公信 CA 证书的替换流程见 `release-deployment-playbook.md` §6。

## 1. 证书体系现状

| 项 | 值 |
|---|---|
| 叶子证书 | `CN=livestock-beta`，SAN = `IP:172.17.10.86`、`IP:172.17.10.223` |
| 根 CA | `CN=NIX184 Local Dev CA`（自签，`basicConstraints: CA:TRUE`） |
| 叶子有效期 | 2026-09-05 → 2028-12-08 |
| 根 CA 有效期 | 2026-09-05 → 2036-09-02 |
| 根 CA SHA-256 | `f2a5e7a9ce8f68728d19c2bcf376d19c14b011675032dd8f28761b388f8cf1e3` |
| 服务端文件 | `release/secrets/certs/fullchain.pem`（叶子+CA）、`release/secrets/certs/privkey.pem` |

仓库只收录**公开的根证书**，用于客户端信任导入：

| 文件 | 用途 |
|---|---|
| `docs/deployment/certs/livestock-internal-root-ca.crt` | PEM，macOS / Linux 导入 |
| `docs/deployment/certs/livestock-internal-root-ca.cer` | DER，Windows 双击导入 |

**私钥（`privkey.pem`、CA 私钥）只在目标机 `~/.ssl-private/` 或旧版本目录，权限 600，绝不入仓库。**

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

双击 `.cer` → **安装证书** → **本地计算机** → **将所有证书放入下列存储** →
浏览选择 **受信任的根证书颁发机构** → 完成。管理员 PowerShell 等价：

```powershell
Import-Certificate -FilePath .\livestock-internal-root-ca.cer `
  -CertStoreLocation Cert:\LocalMachine\Root
```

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

## 5. 轮换与到期

| 事件 | 动作 |
|---|---|
| 叶子证书 2028-12-08 到期 | 用同一 CA 重签（§3 方式），替换 `fullchain.pem`/`privkey.pem`，重启 nginx；客户端无需重装 |
| 根 CA 2036-09-02 到期 / 换 CA | 重签叶子 + 所有客户端重新安装新根证书；旧根不要提前删除 |
| 换机/换 IP | 重签时更新 `--san` 覆盖新地址；两台机器都要同步 |
| 回滚 | 旧版本目录里保留 env/certs，`down` 新栈后旧目录 `up -d` 即回滚 |

升级到新版本目录时**不会自动同步证书**——证书从旧目录继承（§2）；手动改证书后要确认两台机器都替换。

## 6. 排障

| 症状 | 原因 / 处理 |
|---|---|
| 地址栏“不安全” | 客户端未信任根 CA（§4）；不是链路明文 |
| `ERR_CERT_AUTHORITY_INVALID` | 同上；或导入的是叶子证书而非根 CA |
| 名称不匹配 `ERR_CERT_COMMON_NAME_INVALID` | SAN 缺实际访问地址，重签补 `IP:` |
| `Verify return code: 19` | 本地未信任自签根（装根证书后再验） |
| HSTS 头缺失 | 检查 `nginx.release.conf` 各处 `add_header`：4 个 location 写了 `add_header` 时会覆盖外层，需各自带全量头部 |
| http 访问不跳转 | 80 server 块必须 `return 301 https://...`；当前两台均已 301 |

## 7. 安全须知

- 本 CA **仅用于我方 beta 演示环境**；客户环境交付走公信 CA（playbook §6）。
- 不要用“忽略证书校验”的客户端配置做全局降级。
- 证书错误时浏览器会忽略 HSTS 头（RFC 6797），因此不会把自签错误“固化”成访问障碍。
