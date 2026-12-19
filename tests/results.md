# 実行結果

Linux x86_64、Docker Engine 29.9.2、Compose 2.40.3、rootless、vfs。Docker Compose ビルド・起動成功。新規ボリュームでデータ生成後、同じボリュームでコンテナを再作成し、次の結果を得た。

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

## VS Code 開発モードの検証

既存コンテナにテスト用のソースコピーと別の Tomcat を用意し、開発用 run.sh の起動末尾をテスト用に変更。既存 DB を再起動せず、HTTP ポートはコンテナ内部の 18080 を使用した。Compose 設定は config で検証。

- main.jsp の変更は約1秒、Yzr.java は約4秒で HTTP 応答に反映（今回の計測例）。CSS・JavaScript の変更も取得できた。
- Java のコンパイル失敗時に旧クラスで応答し、修正後に再読み込みできた。
- JDK 6 の jdb から JDWP に接続し、Yzr.service の218行目で停止、引数・スタックを確認後に再開した。
- クラウド側のディスク容量制限により、新イメージを使った Compose の再作成は未検証。Mac のファイル共有、VS Code の Java 拡張での接続、Chrome でのステップ実行も未検証。
