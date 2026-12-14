# Shared serving config, included at server level by the port-80
# public-entry server and the port-443 TLS server in nginx.conf
# (#81 follow-up). Keep this file free of ${...} — the Dockerfile bakes
# it verbatim (only nginx.conf gets the port substitution).
# NOTE: filename must not match /etc/nginx/conf.d/*.conf, otherwise the
# stock image would also load it top-level where `location` is illegal.

# ── Gzip compression: main.dart.js (5MB→~1.2MB), canvaskit.wasm (7MB→~2.5MB) ──
gzip on;
gzip_min_length 1024;
gzip_comp_level 6;
gzip_types text/plain text/css text/javascript application/javascript application/json application/wasm;
gzip_vary on;

# ── Tile proxy: 404 passthrough — 前端 SmartTileProvider 据此降级（原设计 §3.1）──
location /tiles/ {
    proxy_pass http://tileserver:8080/data/;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    add_header Cache-Control "public, max-age=2592000";
}

location ~* ^/api/v1/farms/[0-9]+/signals/stream$ {
    proxy_pass http://app:8080;
    proxy_http_version 1.1;
    proxy_set_header Connection "";
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_buffering off;
    proxy_cache off;
    proxy_read_timeout 120s;
    chunked_transfer_encoding on;
}

location /api/v1/ {
    proxy_pass http://app:8080;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
}

location /health {
    proxy_pass http://app:8080/health;
}

# Cache-bust main.dart.js — Flutter web entry point changes every build
location = /main.dart.js {
    root /usr/share/nginx/html;
    add_header Cache-Control "no-cache, no-store, must-revalidate";
    add_header Pragma "no-cache";
}

# index.html must revalidate on every load too — it is the entry that
# pulls the fixed-name main.dart.js, and heuristic caching of a stale
# index keeps returning users on the previous release.
location = /index.html {
    root /usr/share/nginx/html;
    add_header Cache-Control "no-cache, no-store, must-revalidate";
    add_header Pragma "no-cache";
}

location / {
    root /usr/share/nginx/html;
    index index.html;
    try_files $uri /index.html;
}
