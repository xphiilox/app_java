#!/bin/sh
set -eu
cd "$(dirname "$0")"
export PATH="$PATH:/Applications/Docker.app/Contents/Resources/bin:$HOME/.docker/bin:/usr/local/bin:/opt/homebrew/bin"
url=http://127.0.0.1:8080/yzr
mac=$(uname -s)
if ! command -v docker >/dev/null; then
    echo 'Docker Desktop が必要です。 https://www.docker.com/products/docker-desktop/' >&2
    exit 1
fi
if ! docker info >/dev/null 2>&1; then
    if [ "$mac" != Darwin ]; then echo 'Docker を起動してください。' >&2; exit 1; fi
    echo 'Docker Desktop の起動を待っています…'
    open -a Docker
    n=0
    until docker info >/dev/null 2>&1; do
        n=$((n+1))
        if [ "$n" -ge 90 ]; then echo 'Docker Desktop の初期設定を確認してください。' >&2; exit 1; fi
        sleep 2
    done
fi
echo 'ユウザロックをビルドしています。初回はダウンロードに数分かかります。'
docker compose up --build -d
if [ "${YZR_DEV:-}" = 1 ]; then
    mkdir -p target/jetty
    docker compose exec -T yzr cat /jetty/lib/servlet-api-2.5.jar > target/jetty/servlet-api.jar
    echo "VS Code: YZR | Jetty に接続 (127.0.0.1:5005)"
fi
echo 'ログイン画面の準備中です…'
n=0
until curl --noproxy '*' -fs --max-time 4 "$url" | grep -q 'name=csrf'; do
    n=$((n+1))
    if [ "$n" -ge 120 ] || [ -z "$(docker compose ps --status running -q yzr)" ]; then
        echo 'ログイン画面が応答しません。直近のログを表示します。' >&2
        docker compose logs --tail 30 yzr >&2
        exit 1
    fi
    sleep 2
done
echo "起動完了 $url"
echo '初期 ID は admin です。'
if [ "$mac" = Darwin ]; then
    open "$url"
    if command -v pbcopy >/dev/null && [ -t 0 ]; then
        printf '初期パスワードをクリップボードにコピーしますか？ [y/N] '
        read -r answer || answer=''
        case "$answer" in
            y|Y) password=$(docker compose exec -T yzr cat /data/initial)
                 printf '%s' "$password" | pbcopy
                 unset password ;;
        esac
    fi
fi
