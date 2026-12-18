#!/bin/sh
set -eu
umask 077
cd /mysql
if [ ! -f /data/ready ]; then
  mkdir /data/store
  head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n' >/data/key
  scripts/mysql_install_db --no-defaults --force --basedir=/mysql --datadir=/data/store
  {
    echo 'USE mysql;'
    echo 'DELETE FROM user;'
    echo 'DELETE FROM db;'
    echo "INSERT INTO user(Host,User,Password) VALUES('127.0.0.1','yzr',PASSWORD('$(cat /data/key)'));"
    echo "INSERT INTO db(Host,Db,User,Select_priv,Insert_priv,Update_priv) VALUES('127.0.0.1','yzr','yzr','Y','Y','Y');"
    cat /init.sql
  } | bin/mysqld --no-defaults --bootstrap --basedir=/mysql --datadir=/data/store
  touch /data/ready
fi
bin/mysqld --no-defaults --basedir=/mysql --datadir=/data/store --bind-address=127.0.0.1 --skip-name-resolve --local-infile=0 --sql-mode=STRICT_ALL_TABLES --character-set-server=utf8 --socket=/tmp/yz.sock &
db=$!
trap 'kill "$db"; wait "$db"' EXIT
/jdk/bin/java -cp '/tom/lib/*:/tom/webapps/ROOT/WEB-INF/classes' yzr.Seed
/tom/bin/catalina.sh run &
app=$!
trap 'kill "$app"; wait "$app" || true; exit 0' TERM INT
wait "$app"
