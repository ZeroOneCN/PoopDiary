#!/usr/bin/env bash
# 便便日记排行榜服务部署脚本（Ubuntu / Debian，Node 22+）
#
# 用法（在服务器上 root 执行）：
#   bash server/deploy.sh
#
# 可选环境变量：
#   PORT=8787            服务端口
#   SERVICE_NAME=poop-leaderboard
#   REPO_DIR=/root/www/PoopDiary
#
# 脚本只负责拉代码、装 systemd 服务并启动；nginx 反代片段会打印在最后，
# 需要手动加进 apps.01iot.top 的 server 块后再 reload。
set -euo pipefail

PORT="${PORT:-8787}"
SERVICE_NAME="${SERVICE_NAME:-poop-leaderboard}"
REPO_DIR="${REPO_DIR:-/root/www/PoopDiary}"
NODE_BIN="$(command -v node || true)"

if [[ -z "$NODE_BIN" ]]; then
  echo "未找到 node，请先安装 Node 22 及以上版本" >&2
  exit 1
fi

if [[ -d "$REPO_DIR/.git" ]]; then
  git -C "$REPO_DIR" pull --ff-only
else
  git clone https://github.com/ZeroOneCN/PoopDiary.git "$REPO_DIR"
fi

cat > "/etc/systemd/system/${SERVICE_NAME}.service" <<EOF
[Unit]
Description=Poop Diary Leaderboard
After=network.target

[Service]
Type=simple
WorkingDirectory=${REPO_DIR}
ExecStart=${NODE_BIN} ${REPO_DIR}/server/server.mjs
Environment=PORT=${PORT}
Environment=DB_FILE=${REPO_DIR}/server/poop.db
Restart=always
RestartSec=3

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable --now "${SERVICE_NAME}"
sleep 1
curl -fsS "http://127.0.0.1:${PORT}/healthz" || {
  echo "服务未就绪，查看日志：journalctl -u ${SERVICE_NAME} -n 50 --no-pager" >&2
  exit 1
}

cat <<EOF

服务已启动：${SERVICE_NAME}，监听 127.0.0.1:${PORT}

在 apps.01iot.top 的 nginx server 块中加入：

location /api/poop/ {
    proxy_pass http://127.0.0.1:${PORT};
    proxy_http_version 1.1;
    proxy_set_header Host \$host;
    proxy_set_header X-Real-IP \$remote_addr;
    proxy_set_header X-Forwarded-For \$proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto \$scheme;
    proxy_read_timeout 15s;
}

然后：nginx -t && systemctl reload nginx
EOF
