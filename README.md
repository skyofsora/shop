# Shop — AWS / Linux インフラ・運用ポートフォリオ

既存の Spring Boot 製ショッピングモールを workload として活用し、ローカル実行環境の復旧、AWS（EC2 / Linux）への手動構築、セキュリティ・運用判断、コンテナ化・CI の基礎を段階的に検証しているポートフォリオプロジェクトです。

※ 決済機能の完全復旧やアプリの新規開発ではなく、**「問題 → 選択理由 → 実装 → 検証結果 → 残課題」を根拠付きで説明できるインフラ・運用実績づくり**を目的としています。

## 技術スタック

- **Application:** Java 21 / Spring Boot / Maven Wrapper (`./mvnw`)
- **Database:** MariaDB 10.11（テスト時のみ H2 インメモリ DB）
- **Infrastructure / OS:** AWS EC2（`ap-northeast-1` / Amazon Linux 2023 / `t3.micro` / 暗号化 8 GiB gp3 EBS）
- **Network / Operations:** Nginx（80 → 8080 リバースプロキシ）、systemd（`shop.service`）、AWS Systems Manager Session Manager、IMDSv2 必須
- **Container / CI:** Docker、Docker Compose、GitHub Actions（Java 21 smoke test + Docker image build）

## プロジェクトの進め方と検証結果

| 領域 | 課題 | 選択と実装 | 検証状況 |
| --- | --- | --- | --- |
| ローカル復旧 | Java / Maven Wrapper・DB 接続の不整合 | Java 21 と `./mvnw` を復旧し、デフォルトを安全な `local` profile に分離（過去の RDS・個人メール設定を除去） | ローカルで会員登録・メール認証・ログイン・商品登録/編集・ページネーションを確認済み |
| EC2 手動構築 | 外部環境での起動・運用手順が未整備 | コストと複雑度を抑えるため単一 EC2 にアプリと MariaDB を同居させ、`systemd` + `Nginx` で構成 | 内部 8080 / Nginx 80 / 外部 IP 制限下で `/actuator/health` が HTTP 200 / `UP` |
| 再起動復旧 | インスタンス停止・起動後の挙動が未確認 | `mariadb` / `shop` / `nginx` を自動起動設定 | 再起動後の自動復旧と、新 IP / SG 更新後の外部疎通を確認済み |
| 実ユーザー導線 | health check 以外の実動作が未確認 | 空の EC2 MariaDB 上で手動検証 | メール認証付き会員登録・ログイン・商品/画像アップロード・詳細表示・カート追加を確認済み |
| セキュリティ整理 | 未検証の決済・外部連携が残存 | 未検証の決済/注文キャンセル API を `503` で無効化し、`/kakaopay/**` を拒否。不要な OpenAI 連携・スクレイパー・IDE メタデータを削除 | `ShopApplicationSmokeTest` で決済無効化 (`503`) を検証 |
| コンテナ / CI | 環境再現性と自動チェックが未整備 | `Dockerfile` / `compose.yaml` / H2 `test` profile / GitHub Actions CI（`contents: read`）を追加 | ファイル構成・設定追加済み（`master` push 後の CI 実行確認・ローカル Compose 起動確認は次工程） |

## セキュリティ・運用上の判断

- **SSH 22番ポート非開放:** キーペアを作らず、`shop-ec2-ssm-role`（`AmazonSSMManagedInstanceCore`）経由の Session Manager で管理します。
- **IMDSv2 必須 / 最小公開:** HTTP 80 は作業者のグローバル IP `/32` のみに制限し、アプリポート 8080 は外部に公開しません。
- **機密情報の分離:** DB・メール・OAuth の実値はリポジトリに含めず、EC2 では `/etc/shop/shop.env`（`root:ec2-user`, `640`）で管理します。テンプレートは `deploy/shop.env.example` と `.env.example` を参照してください。
- **Health Check の責務分離:** 任意機能であるメール送信障害でサービス全体を異常判定しないよう、`ec2` profile では mail health indicator を除外しています（`/actuator/health` の詳細は外部非公開）。

## 実行方法

### 1. ローカル実行（`local` profile）

Java 21 と MariaDB 10.11（`shop_local` DB と `shop_app` アカウント）が必要です。実際のパスワード・メール情報は環境変数で指定します。

```bash
brew services start mariadb@10.11

unset SHOP_DB_PASSWORD
read -s "SHOP_DB_PASSWORD?MariaDB password: "
export SHOP_DB_PASSWORD
echo

# メール認証を試す場合のみ設定
read -r "SHOP_MAIL_USERNAME?Gmail address: "
export SHOP_MAIL_USERNAME
unset SHOP_MAIL_PASSWORD
read -s "SHOP_MAIL_PASSWORD?Gmail app password: "
export SHOP_MAIL_PASSWORD
echo

./mvnw spring-boot:run
```

- メイン画面: <http://localhost:8080/>
- ログイン: <http://localhost:8080/members/login>
- 会員登録: <http://localhost:8080/members/new>

アップロード画像は `.local/uploads/` に保存され、Git 管理対象外です。

### 2. Docker Compose（構成済み / 実行検証予定）

`.env.example` を `.env` にコピーし、DB パスワードを設定してから起動できます。

```bash
cp .env.example .env
docker compose up --build
```

### 3. テスト（H2 インメモリ DB）

MariaDB・Gmail・AWS 認証情報なしで最小 smoke test（health、メイン画面、決済無効化）を実行できます。

```bash
./mvnw test
```

## 関連ドキュメント

- [EC2 手動デプロイ記録](docs/deployments/2026-11-16-ec2-manual-deployment.md)
- [セキュリティ確認メモ](docs/security-review.md)
- [Infrastructure / Cloud ポートフォリオ ロードマップ](docs/roadmap.md)
- [トラブルシューティング: ローカル MariaDB 認証](docs/troubleshooting/2026-09-09-local-mariadb-authentication.md)
- [トラブルシューティング: Maven Wrapper 復旧](docs/troubleshooting/2026-09-09-maven-wrapper-recovery.md)

## 現在の制限と次のステップ

- **単一構成の限界:** EC2 1台にアプリと MariaDB を同居させており、冗長化・自動復旧・バックアップは未構成です。
- **公開設定の未整備:** ドメイン・HTTPS・一般公開ポリシーは未適用です。
- **スキーマ管理:** 現在は `spring.jpa.hibernate.ddl-auto=update` を使用しています（将来的に Flyway 等のマイグレーションツールと `validate` への移行を検討）。
- **テスト範囲:** 自動テストは最小 smoke test 3件のみで、商品登録・メール認証・カート等の業務フローテストは未実装です。
- **決済 / OAuth:** KakaoPay 決済は未検証のため無効化済み、OAuth ログインは未検証です。
- **次工程:** GitHub Actions CI の初回実行確認、Docker Compose 起動検証、Terraform によるインフラ再現、CloudWatch Logs / アラーム追加、障害対応シナリオの記録。
