# VS Code で YZR の動きを追う

## 1. 最初の起動

Mac のローカルターミナルで実行する。未保存の変更があれば先に保存する。既に取得済みの app_java と通常起動の DB を使い続ける。開発モードへの切替時はコンテナが再作成されるため、処理中の画面は先に終了しておく。

```sh
cd ~/dev/app_java && git pull --ff-only && ./YZR-Dev.command
```

次回は Finder で **YZR-Dev.command** をダブルクリックする。VS Code の「ファイル → フォルダーを開く」で **app_java** を開く。親の dev や web だけを開くとデバッグ設定が読み込まれない。ログイン画面は http://127.0.0.1:8080/yzr 。起動後、ターミナルを閉じてもコンテナは稼働する。

## 2. JSP の文字を変えてみる

1. VS Code で ⌘P を押して `web/WEB-INF/main.jsp` を開く。
2. フッターの `教育用` を `JSP の練習中` に変更。⌘S で保存する。
3. 2秒ほど待ちブラウザーで ⌘R。ログインしなくてもフッターの変化が分かる。反映が遅い場合は数秒待ち、⌘Shift+R。
4. ⌘Z で元に戻してもう一度保存する。

次は `<main>` の直前に次の行を追加する。更新するたびに Jetty がリクエストを処理した時刻が変わる。表示時刻はコンテナのタイムゾーン。

```jsp
<p>サーバー時刻：<%= new java.util.Date() %></p>
```

`<%= ... %>` は Java の式の値を HTML に書き出す。入力欄の値をそのまま出力しない。現在の JSP では `request.getAttribute("body")` が画面の大部分を表示する。中身を用意するのは Java 側。

## 3. Java も変えてみる

対象は src/yzr のアプリケーションコード。server/JettyMain.java はサーバー起動処理のため、変更した場合は YZR-Dev.command を再実行する。

`src/yzr/Yzr.java` で「利用者認証」を検索し「購買部ログイン」に変えて保存する。コンテナ内の Java 6 がデバッグ情報付きでコンパイルし、Jetty が Web アプリを再読み込みする。数秒待ってログイン画面を更新する。必要ならログアウトする。再読み込みでセッションが失われることがある。

```sh
cd ~/dev/app_java
docker compose logs --tail 40 -f yzr
```

`Java compilation OK` の後に Jetty の再読み込みを待つ。コンパイル失敗時は直前のクラスが動き続ける。エラー箇所を直して保存する。ログ追跡の終了は Ctrl+C。JSP の構文エラーはページを開いたときに検出される。Java ファイルやクラスの削除・改名時は開発モードを再起動する。初期データ生成は初期化済み DB では再実行されない。

## 4. ブレークポイントで止める

1. VS Code の拡張機能で推奨の **Language Support for Java by Red Hat** と **Debugger for Java** をインストールする。拡張機能が必要とする言語サーバー用 JDK とアプリ実行用の Java 6 は独立している。拡張機能の初期化完了を待つ。開発起動時に Servlet API を target/jetty に取り出す。
2. `src/yzr/Yzr.java` を開き、`protected void service` の直下にある最初の if 文の左余白をクリックする。赤い丸が付く。
3. 「実行とデバッグ」で **YZR | Jetty に接続** を選び F5。ブラウザーで /yzr を再読み込みすると、VS Code でその行に止まる。止めている間はブラウザーが待ち状態になる。
4. 「変数」の req、res を展開する。F10 で次の行へ、F11 でメソッドの内部へ、F5 で再開する。Java 保存後にブレークポイントが無効になったら、再読み込み完了後にデバッガーを切断し、再接続する。
5. `Screen.run` の `r.getRequestDispatcher` の行で止める。ウォッチに `page` と `html.toString()` を追加すると、JSP に渡す直前の表示内容を追える。セッション情報やトークンを共有しない。

### 画面が表示される順番

|順番|ファイル・処理|確認する点|
|---|---|---|
|1|web/WEB-INF/web.xml|/yzr から yzr.Yzr への割り当て|
|2|Yzr.service|リクエスト処理の入口、DB 接続|
|3|Screen.run|ログイン、画面の選択、権限チェック|
|4|Screen.view と list|ログイン後の画面、SELECT と HTML 組み立て|
|5|main.jsp|body の埋め込み、共通の見出しとフッター|
|6|style.css と screen.js|ブラウザーで適用される見た目と登録確認|

更新時は Screen.change からコミット後にリダイレクトし、次の GET で表示する。JSP は Jetty が生成した Java として動くため、この設定で直接ステップ実行する対象は .java ファイル。ブラウザー側の JavaScript は Chrome があれば別のデバッグ構成を選び、screen.js の submit ハンドラーで止められる。

## 5. 開発を終える

Java デバッガーは認証なしでプロセスを操作できる。開発中だけホストの 127.0.0.1:5005 に公開する。他の利用者がいる環境では使わず、転送・外部公開しない。通常モードへ戻すには **YZR.command** を起動する。完全に停止するには以下を実行する。DB は保持される。

```sh
cd ~/dev/app_java && docker compose -f compose.yaml -f compose.dev.yaml down
```

VS Code の保存で変わるのは Mac の作業ファイルと開発中の画面。GitHub やクラウド環境には自動反映されない。
