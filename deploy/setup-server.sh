#!/bin/bash

# 새 서버를 처음 한 번 준비한다. 여러 번 실행해도 이미 된 일은 건너뛴다.
# 대상: Ubuntu, ubuntu 사용자 (배포 스크립트가 /home/ubuntu/rp-gym을 쓴다)

set -euo pipefail

PROJECT_PATH="/home/ubuntu/rp-gym"
SWAP_FILE="/swapfile"
SWAP_SIZE="2G"

if [ "$(id -un)" != "ubuntu" ]; then
    echo "ubuntu 사용자로 실행해 주세요."
    exit 1
fi

. /etc/os-release

if [ "${ID}" != "ubuntu" ]; then
    echo "Ubuntu 서버에서 실행해 주세요."
    exit 1
fi

echo "[1/4] Docker 설치"

# Docker 공식 저장소에서 설치한다. Ubuntu 기본 저장소의 docker.io에는 Compose 플러그인이 따로 있다
if ! docker compose version > /dev/null 2>&1; then
    sudo apt-get update -q
    sudo apt-get install -y -q ca-certificates curl

    sudo install -m 0755 -d /etc/apt/keyrings
    sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
    sudo chmod a+r /etc/apt/keyrings/docker.asc

    echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu ${VERSION_CODENAME} stable" \
        | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

    sudo apt-get update -q
    sudo apt-get install -y -q docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
fi

# 배포 스크립트가 sudo 없이 docker를 실행한다. 다시 접속한 뒤부터 적용된다
sudo usermod -aG docker ubuntu

echo "[2/4] 컨테이너 로그 크기 제한"

# 제한이 없으면 로그가 디스크를 가득 채울 수 있다. 컨테이너마다 10MB 파일 3개까지만 남긴다
if [ ! -f /etc/docker/daemon.json ]; then
    sudo mkdir -p /etc/docker
    sudo tee /etc/docker/daemon.json > /dev/null <<'EOF'
{
  "log-driver": "json-file",
  "log-opts": { "max-size": "10m", "max-file": "3" }
}
EOF
    sudo systemctl restart docker
fi

sudo systemctl enable --quiet docker

echo "[3/4] 스왑 ${SWAP_SIZE}"

# 메모리가 잠깐 모자랄 때 프로세스가 강제 종료되지 않게 하는 여유분이다
if [ ! -f "${SWAP_FILE}" ]; then
    sudo fallocate -l "${SWAP_SIZE}" "${SWAP_FILE}"
    sudo chmod 600 "${SWAP_FILE}"
    sudo mkswap "${SWAP_FILE}" > /dev/null
fi

if ! grep -q "^${SWAP_FILE} " /etc/fstab; then
    echo "${SWAP_FILE} none swap sw 0 0" | sudo tee -a /etc/fstab > /dev/null
fi

if ! sudo swapon --show=NAME --noheadings | grep -qx "${SWAP_FILE}"; then
    sudo swapon "${SWAP_FILE}"
fi

echo "[4/4] 배포 폴더"

mkdir -p "${PROJECT_PATH}/nginx" "${PROJECT_PATH}/deploy"

# 현재 색을 blue로 적어 두면 첫 배포는 green으로 간다. 이후에는 deploy.sh가 관리하므로 덮어쓰지 않는다
if [ ! -f "${PROJECT_PATH}/nginx/service-url.inc" ]; then
    cat > "${PROJECT_PATH}/nginx/service-url.inc" <<'EOF'
upstream gateway {
    server gateway-blue:19001;
}

map $host $web_root {
    default /usr/share/nginx/web/blue;
}
EOF
fi

echo "준비가 끝났습니다. 접속을 끊었다가 다시 접속한 뒤 'docker ps'가 되는지 확인해 주세요."
