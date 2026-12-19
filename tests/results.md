# 実行結果

Linux x86_64、Java 6、Jetty 7.6.21.v20160908、MySQL 5.1.73。通常・開発の両構成で以下の結果を確認した。

ディスク容量に合わせ、検証用 Docker コンテナに JDK、MySQL、Jetty の公式配布物から展開したライブラリとコンパイル済みのアプリをマウントした。通常は start.sh、開発は dev/run.sh を起動し、それぞれ空の一時 DB に初期データを生成した。テストはコンテナの指定とホスト側ポート（18080）のみ変更した。Dockerfile は docker build --check、両 Compose 構成は config -q で確認。配布 Dockerfile のフルビルドおよび既存 DB からの切替は未検証。

## tests/counts.sh（JDBC 実測）と tests/test.py（HTTP 結合テスト）

```
sites 5
masters WHERE kind='item' 5000
masters WHERE kind='supplier' 500
orders 20000
stock 10000
PASS login and menu
PASS CSV import/export, rollback and CSRF
PASS purchasing, stock, history and duplicate prevention
PASS deferred sharing, audit, permissions and logout
```

- 初期管理者のログイン、メニューを含む認証後19画面の取得、マスター出力、部門取込、不正な単位を含む一括登録の全件取消、CSRF トークン不一致を確認。
- 棚卸、出庫、在庫不足の拒否、購買依頼から検収までの状態遷移、順序違反、二重検収の拒否、残数と履歴を確認。
- 在庫共有後の入庫と他拠点照会の差、閲覧者の登録、操作ログ、閲覧者の管理・承認拒否、ログアウトを確認。

Apple Silicon 実機、ブラウザーの表示・JavaScript 操作、全マスターの全入力パターン、同時負荷、長期運用、セキュリティ監査は未検証。HTTP テストはブラウザーの確認ダイアログを経由しない。

## Jetty の画面と開発モード

- /、/yzr、/style.css、/screen.js が HTTP 200。/WEB-INF/main.jsp への直接アクセスは HTTP 404。
- main.jsp のフッター変更と Yzr.java の見出し変更が再ビルドせず HTTP 応答に反映された。
- JDK 6 の jdb で JDWP に接続し、Yzr.service の218行目で停止。引数の型が org.eclipse.jetty.server.Request と org.eclipse.jetty.server.Response であることを確認し再開。
- Mac のファイル共有、VS Code の拡張による接続は未検証。
