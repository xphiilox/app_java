# YZR 設計資料

## システム構成図

```mermaid
flowchart LR
 B[ローカルブラウザー] -->|127.0.0.1:8080| W
 subgraph Docker / linux amd64
 W[Jetty 7.6.21.v20160908 / Java 6] --> Y[Servlet 2.5 Yzr]
 Y --> J[JSP 2.1 / HTML]
 Y -->|JDBC| D[(MySQL 5.1.73)]
 S[Seed.java] -->|初回のみ投入| D
 D --> V[(data ボリューム)]
 end
 M[担当者] <-->|CSV 手作業| B
```

単一プロセス構成のアプリと別プロセスの DB を同じコンテナに収容。起動順は start.sh → MySQL → Seed → Jetty。Servlet が認可、画面生成、入力検証、SQL、トランザクションを兼務する。画面項目と処理は配列の添字に依存し、変更の影響を追いにくい。刷新演習ではこれらの依存関係も調査対象とする。

## 業務フロー図

```mermaid
flowchart TD
 R[購買依頼 REQUEST] -->|仕入先・通貨・単価| O[発注 ORDER]
 O -->|承認者| A[承認済 APPROVED]
 A -->|入荷登録| I[入荷済 RECEIVED]
 I -->|検収| D[検収済 DONE]
 D -->|全量を棚Aに加算| S[自拠点在庫]
 T[入出庫・実棚数入力] --> S
 S --> H[在庫履歴]
 S -->|手動共有| P[他拠点向け残高]
 L[拠点別マスター] -->|CSV出力| C[手作業で名称・単位を編集]
 C -->|移管先で貼付| L
```

依頼番号と発注番号は同一。次の状態に進む更新は拠点・番号・現在状態が一致する場合のみ成功する。検収、在庫増減、履歴、操作記録は同じトランザクションで確定する。在庫行は更新前に FOR UPDATE でロックする。棚卸は差分を履歴に残す。

## ER 図

```mermaid
erDiagram
 sites ||--o{ masters : owns
 sites ||--o{ accounts : assigns
 sites ||--o{ orders : requests
 sites ||--o{ stock : maintains
 masters }o..o{ orders : codes
 masters ||..o{ stock : item
 stock ||--o{ moves : records
 orders o|--o{ moves : acceptance
 accounts ||..o{ audit : operates
 accounts ||..o{ moves : enters
```

実線は外部キー、破線は論理参照。マスター種別を含むコード照合はアプリ側で行う。利用者の所属変更後も履歴の拠点は当時の値を保持する。

## テーブル定義書

MySQL InnoDB、utf8_bin。以下の括弧内は長さまたは精度。厳密な NULL 制約・索引は [初期化 SQL](../db/init.sql) を参照。番号 id はすべて INT 自動採番。日時はコンテナの時計による。

|表|主キー|列名・型と意味|
|---|---|---|
|sites|site|site CHAR(2) 拠点コード、label VARCHAR(80) 工場名|
|masters|site, kind, code|site CHAR(2) 所管、kind VARCHAR(12) 種別 item/supplier/dept/currency/unit、code VARCHAR(32) 拠点内コード、label VARCHAR(80) 現地名称、unit VARCHAR(32) 品目の単位コード。他種別は空文字|
|accounts|login|login VARCHAR(32) 全社ID、site CHAR(2) 所属、priv VARCHAR(12) 権限、salt CHAR(32) 乱数、digest CHAR(64) PBKDF2 導出値|
|orders|id|site CHAR(2) 依頼元、dept/item/supplier/currency 各 VARCHAR(32) 部門・品目・仕入先・通貨、qty INT 数量、price DECIMAL(14,2) 単価、stage VARCHAR(12) 状態、created DATETIME 依頼日時。依頼段階は仕入先・通貨・単価未定|
|stock|site, item, bin|site CHAR(2) 保有拠点、item VARCHAR(32) 品目、bin CHAR(1) 棚 A/B、qty INT 現在数、shared INT 公開数、synced DATETIME 最終共有日時|
|moves|id|site/item/bin は stock と同型、reason VARCHAR(12) IN/OUT/COUNT/ACCEPT、delta INT 符号付増減、balance INT 処理後残数、po INT 検収時の発注番号、login VARCHAR(32) 担当、stamp DATETIME 処理日時|
|audit|id|site CHAR(2) 操作元、login VARCHAR(32) 担当、action_name VARCHAR(32) 操作、detail VARCHAR(120) 対象番号等、stamp DATETIME 操作日時|

## 画面一覧

ログイン以外の URL は /yzr?p=識別子。ADMIN は全画面にアクセス可能。STAFF は担当者、APPROVER は承認者、VIEW は照会者、OFF は無効。一般利用者の操作範囲は所属拠点で、在庫照会のみ他拠点の共有値も見える。

|識別子|画面・操作|ADMIN 以外の利用者|
|---|---|---|
|login|認証、セッション開始|未認証|
|home|状態別件数、管理者用拠点切替、各画面へのリンク|全員|
|site|工場の登録・名称更新|なし|
|item|品目と単位の登録・更新、棚の自動作成|STAFF|
|supplier|仕入先の登録・更新|STAFF|
|dept|部門の登録・更新|STAFF|
|currency|通貨の登録・更新|STAFF|
|unit|単位の登録・更新|STAFF|
|users|利用者登録、所属・権限・パスワード再設定|なし|
|request|購買依頼|STAFF|
|order|発注登録|STAFF|
|approve|発注承認|APPROVER|
|search|全状態の発注一覧・部分一致検索|全員|
|receive|入荷登録|STAFF|
|accept|検収処理|STAFF|
|stock|在庫照会、共有実行|全員、共有実行は STAFF と ADMIN|
|transfer|入出庫|STAFF|
|count|棚卸|STAFF|
|history|在庫履歴|全員|
|audit|ログイン・ログアウト、更新、CSV 出力の記録|なし|

CSV は site から unit までの各マスター画面に配置。ログアウトは各認証済み画面の共通ボタン。
