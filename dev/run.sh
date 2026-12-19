#!/bin/sh
set -eu
umask 077
cd "$(dirname "$0")/.."
project=$PWD
export CATALINA_HOME=/tom
export CATALINA_BASE=$(mktemp -d /tmp/yzr-dev.XXXXXX)
base=$CATALINA_BASE
root=$base/webapps/ROOT
mkdir -p "$root" "$base/logs" "$base/temp" "$base/work"
cp -R /tom/conf "$base/"
chmod -R u+rwX "$base/conf"
sed -i 's/<Context>/<Context cachingAllowed="false" reloadable="true">/' "$base/conf/context.xml"
sed -i 's/<Engine name=/<Engine backgroundProcessorDelay="2" name=/' "$base/conf/server.xml"
sed -i '/<servlet-class>org.apache.jasper.servlet.JspServlet<\/servlet-class>/a\        <init-param><param-name>modificationTestInterval</param-name><param-value>0</param-value></init-param>' "$base/conf/web.xml"
export CATALINA_OPTS="-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=5005"

compile() {
    stage="$base/build"
    rm -rf "$stage"
    mkdir "$stage"
    mkdir "$stage/classes"
    cp -R "$project/src" "$stage/src"
    if /jdk/bin/javac -g -encoding UTF-8 -cp '/tom/lib/*' -d "$stage/classes" "$stage"/src/yzr/*.java; then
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
            sync_web && web_sig=$new_web
        fi
        new_src=$(signature src)
        if [ "$new_src" != "$java_sig" ]; then
            java_sig=$new_src
            compile || :
        fi
    done
}
web_sig=$(signature web)
java_sig=$(signature src)
sync_web
compile
watch_sources &
exec sh /start.sh
