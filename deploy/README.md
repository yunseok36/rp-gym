# 서버 준비와 첫 배포

AWS Lightsail 서버 한 대에 배포하는 순서다. 처음 한 번만 하면 되고, 이후에는 `main`에 푸시할 때마다 자동으로 배포된다.

- 비밀번호, 키, 토큰은 GitHub Secrets에만 넣는다. 커밋하거나 채팅에 붙여 넣지 않는다.
- 비용은 3번에서 서버를 만들 때부터 발생한다. 1, 2번을 먼저 끝낸다.

## 1. AWS 예산 알림 (비용 없음)

1. AWS에 로그인하고 루트 계정에 MFA(2단계 인증)를 켠다.
2. **Billing and Cost Management → Budgets → Create budget**에서 월 예산을 만든다. 예: `50 USD`, 80%와 100%에서 이메일 알림
3. 신규 계정의 크레딧은 **Billing → Credits**에서 확인한다.

예산은 알림만 보내고 서버를 멈추지는 않는다.

## 2. 도메인 (비용 없음)

1. <https://www.duckdns.org>에 로그인해 이름을 하나 만든다. 주소는 `이름.duckdns.org`가 된다.
2. IP는 서버를 만든 뒤에 넣으므로 그대로 둔다.

## 3. Lightsail 서버 (비용 발생)

서울 리전, 8GB 플랜 기준 월 $44, 세금 별도 (2026년 12월 AWS 가격표). 만들기 전에 화면의 금액을 확인한다.
**서버를 멈춰도 요금은 계속 나온다.** 그만 쓰려면 서버와 고정 IP를 모두 삭제한다.

1. **Create instance**: Seoul → Linux/Unix → OS Only → **Ubuntu 24.04 LTS** → 듀얼 스택(IPv4 포함) **8GB** 플랜
2. **Networking → Create static IP**로 고정 IP를 만들어 서버에 연결한다. 연결하지 않으면 서버를 껐다 켤 때 주소가 바뀐다. 연결하지 않은 고정 IP에는 요금이 붙는다.
3. 서버의 **Networking → IPv4 Firewall**에서 `HTTP 80`과 `HTTPS 443`을 연다. `SSH 22`는 GitHub Actions가 접속하므로 그대로 둔다. 다른 포트는 열지 않는다.
4. **Account → SSH keys**에서 서울 리전의 기본 키(`.pem`)를 받는다.
5. DuckDNS에 고정 IP를 넣고 **update ip**를 누른다.

## 4. 서버 준비

서버의 **Connect using SSH**를 눌러 브라우저로 접속한 뒤 실행한다.

```bash
curl -fsSL https://raw.githubusercontent.com/yunseok36/rp-gym/develop/deploy/setup-server.sh -o setup-server.sh
bash setup-server.sh
```

Docker 설치, 로그 크기 제한, 스왑 2GB, 배포 폴더 준비를 한다. 끝나면 접속을 끊었다가 다시 접속해 확인한다.

```bash
docker ps      # 권한 오류 없이 빈 목록이 나온다
free -h        # Swap이 2.0Gi로 나온다
```

## 5. GitHub Secrets

배포 과정은 값이 하나라도 비어 있으면 멈춘다. 작은따옴표(`'`)는 쓸 수 없다.

### 자동으로 만드는 값

Git Bash에서 실행한다. 값은 화면에 나오지 않고 바로 등록된다.

```bash
R=yunseok36/rp-gym
openssl rand -hex 32 | gh secret set JWT_SECRET -R $R
openssl rand -hex 24 | gh secret set POSTGRES_PASSWORD -R $R
openssl rand -hex 16 | openssl passwd -apr1 -stdin | gh secret set ZIPKIN_UI_PASSWORD_HASH -R $R
openssl rand -hex 16 | openssl passwd -apr1 -stdin | gh secret set KAFKA_UI_PASSWORD_HASH -R $R
echo admin  | gh secret set ZIPKIN_UI_USER -R $R
echo admin  | gh secret set KAFKA_UI_USER -R $R
echo 100000 | gh secret set ZIPKIN_MEM_MAX_SPANS -R $R
echo 0      | gh secret set TRACING_SAMPLING_PROBABILITY -R $R
```

- `POSTGRES_PASSWORD`는 첫 배포 뒤에 바꾸지 않는다. DB는 처음 만들 때의 비밀번호를 계속 쓰므로, Secret만 바꾸면 앱이 DB에 접속하지 못한다.
- `JWT_SECRET`을 바꾸면 이미 발급된 Access Token을 쓸 수 없게 된다.
- Zipkin과 Kafka UI의 비밀번호는 아무도 모르는 값이 된다. 두 도구를 쓸 때 새로 정한다.

### 직접 넣는 값

저장소의 **Settings → Secrets and variables → Actions → New repository secret**에서 넣는다.

| 이름 | 값 |
|---|---|
| `DOMAIN` | `이름.duckdns.org` (`https://`는 빼고) |
| `EC2_HOST` | 서버의 고정 IP |
| `EC2_SSH_KEY` | 3번에서 받은 `.pem` 파일의 내용 전체 |
| `GRAFANA_ROOT_URL` | `https://이름.duckdns.org/grafana/` |
| `GRAFANA_ADMIN_USER` | Grafana 로그인 아이디 |
| `GRAFANA_ADMIN_PASSWORD` | Grafana 로그인 비밀번호. 인터넷에 열려 있으므로 길게 정한다 |
| `GEMINI_API_KEY` | [Google AI Studio](https://aistudio.google.com/apikey)에서 만든 키. 없으면 `unused` |
| `SLACK_WEBHOOK_URL` | 장애 알림을 받을 Slack Webhook 주소. 없으면 `http://127.0.0.1:9/` |
| `SLACK_BOT_TOKEN` | Slack 앱의 Bot Token. 없으면 `unused` |
| `SLACK_SIGNING_SECRET` | Slack 앱의 Signing Secret. 없으면 `unused` |

- Gemini 키가 없으면 정해진 문구로 퀘스트를 제안한다.
- Slack을 쓰지 않아도 웹에서 퀘스트를 받을 수 있다. 다만 `SLACK_WEBHOOK_URL`이 없으면 장애 알림을 받지 못한다.
- Slack의 수락, 거절 버튼을 쓰려면 Slack 앱의 **Interactivity → Request URL**에 `https://이름.duckdns.org/api/v1/notifications/slack/interactions`를 넣는다.

등록한 이름은 `gh secret list -R yunseok36/rp-gym`으로 확인한다. 모두 18개다.

## 6. 첫 배포

`main`에 푸시하면 테스트, 빌드, 배포가 차례로 실행된다. 첫 배포에서는 HTTPS 인증서도 발급받는다.

| 증상 | 확인할 것 |
|---|---|
| `Secret ... is empty` | 5번에서 빠진 이름 |
| SSH 접속 실패 | `EC2_HOST`, `EC2_SSH_KEY`, 22번 포트 |
| `HTTPS certificate is not available` | DuckDNS의 IP, 80과 443 포트 |
| `Target environment failed to become healthy` | 배포 기록에 나온 앱 로그 |

실패하면 새 버전은 멈추고, 이전 버전이 있으면 그대로 둔다.

## 서버에서 자주 쓰는 명령

```bash
cd ~/rp-gym
docker ps                                                          # 실행 중인 컨테이너
docker stats --no-stream                                           # 메모리와 CPU
docker logs --tail=100 rp-gym-nginx                                # 로그
docker compose -f docker-compose-prod.yml --profile tools up -d zipkin   # 꺼 둔 도구 켜기
```
