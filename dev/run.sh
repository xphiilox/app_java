#!/bin/sh
set -eu
umask 077
cd "$(dirname "$0")/.."
project=$PWD
base=$(mktemp -d /tmp/yzr-dev.XXXXXX)
root=$base/app
mkdir -p "$root"
export YZR_ROOT=$root YZR_RELOAD=$base/reload

compile() {
    stage="$base/build"
    rm -rf "$stage"
    mkdir "$stage"
    mkdir "$stage/classes"
    cp -R "$project/src" "$stage/src"
    if /jdk/bin/javac -g -encoding UTF-8 -cp '/jetty/lib/*' -d "$stage/classes" "$stage"/src/yzr/*.java; then
        mkdir -p "$root/WEB-INF/classes"
        cp -R "$stage/classes/." "$root/WEB-INF/classes/"
        echo '[YZR] Java compilation OK'
    else
        echo '[YZR] Java compilation failed. Fix and save again.' >&2
        return 1
    fi
}
sync_web() {
    # Keep generated classes separate from the read-only host files.
    (cd "$project/web" && find . -type f \( -name "*.jsp" -o -name "*.js" -o -name "*.css" -o -name "web.xml" \) | while IFS= read -r f; do
        if ! cmp -s "$f" "$root/$f"; then
            mkdir -p "$root/$(dirname "$f")"
            cp "$f" "$root/$f"
            chmod u+w "$root/$f"
        fi
    done)
    (cd "$root" && find . -type f ! -path './WEB-INF/classes/*' | while IFS= read -r f; do
        if [ ! -f "$project/web/$f" ]; then rm -f "$f"; fi
    done)
}
signature() {
    find "$1" -type f -exec sha256sum {} + | sort | sha256sum
}
watch_sources() {
    while sleep 1; do
        new_web=$(signature web)
        if [ "$new_web" != "$web_sig" ]; then
            if ! cmp -s web/WEB-INF/web.xml "$root/WEB-INF/web.xml"; then
                sync_web && touch "$YZR_RELOAD"
            else
                sync_web
            fi
            web_sig=$new_web
        fi
        new_src=$(signature src)
        if [ "$new_src" != "$java_sig" ]; then
            java_sig=$new_src
            compile && touch "$YZR_RELOAD" || :
        fi
    done
}
web_sig=$(signature web)
java_sig=$(signature src)
sync_web
compile
watch_sources &
exec sh /start.sh
