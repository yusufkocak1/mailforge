# MailForge — hafif, modüler mail platformu

Poste.io'nun yerine geçen kendi mail sunucumuz. Posta protokollerini olgun motorlar
taşır (Postfix, Rspamd, Dovecot); kiracılar, alan adları, SMTP kimlikleri, limitler,
DKIM ve istatistik bizim Java + Vue uygulamamızdadır. Motorlar kullanıcıları doğrudan
PostgreSQL'deki salt okunur görünümlerden okur; tek doğruluk kaynağı uygulamadır.
Webmail yoktur.

## Modüller

| Modül | Compose dosyası | Konteynerler | Portlar | Müşteriye ne verir |
|---|---|---|---|---|
| Çekirdek (her zaman) | `docker-compose.yml` | Postgres, Redis, Rspamd, Postfix, gateway, backend, panel, certbot | 587 | Panel, alan adı, DNS ve DKIM |
| `smtp` | `compose.smtp.yml` | (Postfix'e 465 eklenir) | 465 | Uygulama SMTP kimlikleri, limitler, gönderim kaydı, teslim webhook'u |
| `inbox` | `compose.inbox.yml` | Dovecot | 25, 993 | Posta kutuları, takma adlar, kota, IMAP |

Sunucuda hangi modüllerin çalışacağını `.env` seçer; ikisi birlikte ya da biri tek başına kurulabilir:

```
COMPOSE_FILE=docker-compose.yml:compose.smtp.yml:compose.inbox.yml
MODULES=smtp,inbox
```

`MODULES`, `COMPOSE_FILE`'daki modüllerle aynı olmalı. Her müşteri (kiracı) için de modüller
panelden ayrı ayrı açılır; kurulu olmayan bir modül hiçbir müşteriye açılamaz.

Yalnız `smtp` kurulduğunda Dovecot hiç çalışmaz ve 25 portu dinlenmez. Postfix'in kimlik
doğrulamasını `mailforge-gateway` yapar (Dovecot auth protokolü), bu yüzden Dovecot'a gerek kalmaz.

## Bileşenler

```
mailforge/
├── backend/          # Spring Boot 3.5, Java 21 (com.mailforge): yönetim API'si
├── gateway/          # Java 21: Postfix SASL, gönderim politikası, teslim günlüğü okuyucu
├── frontend/         # Vue 3 + TypeScript + Vite + Tailwind: panel
├── engine/
│   ├── postfix/      # main.cf/master.cf şablonları, pgsql haritaları
│   ├── dovecot/      # IMAP + LMTP, SQL kimlik doğrulama, kota
│   ├── rspamd/       # spam, DKIM/ARC imzası (anahtarlar Redis'ten)
│   └── certbot/      # Cloudflare DNS doğrulamasıyla Let's Encrypt
├── db/              # mail_reader rolü (her dağıtımda ensure-reader.sql)
├── ci/               # Jenkins betikleri
├── docker-compose.yml, compose.smtp.yml, compose.inbox.yml
└── Jenkinsfile
```

- **gateway**: Postfix her gönderimde ona sorar: kimlik doğru mu, gönderen alan bu kimliğe ait mi
  (Postfix `smtpd_sender_login_maps` ile birlikte), dakika/saat/gün limiti, kiracı günlük kotası,
  askı ve IP kısıtı. Aşımda `4.7.1` ile erteler. Postfix günlüğünden teslim sonuçlarını okuyup
  `delivery_event` tablosuna yazar.
- **backend**: panel ve servis API'si. DKIM anahtarını üretir, şifreli saklar, Rspamd için Redis'e yayımlar.
  Teslim olaylarını kiracının webhook'una imzalı gönderir; yüksek geri dönme ya da ani sıçrama
  görülen SMTP kimliğini otomatik askıya alır.
- Backend çökse bile posta akmaya devam eder; yalnız yönetim işlemleri durur.

## Kurulum

Sunucuya Jenkins ve Portainer ile adım adım kurulum: [DEPLOYMENT.md](DEPLOYMENT.md). Kısa özet:

1. `.env.example` → `.env`, sırları doldur (`DB_PASSWORD`, `DB_READER_PASSWORD`, `JWT_SECRET`,
   `SECRET_ENC_KEY`, `SUPERADMIN_PASSWORD`, `SERVICE_TOKEN`).
2. `docker network create proxy` (NPM ile paylaşılan ağ; zaten varsa geç).
3. `docker compose up -d --build`
4. NPM'de proxy host: `mailforge.kocak.net.tr` → `mailforge-frontend:80`. Mail portları NPM'den geçmez.
5. Cloudflare'de `mail.kocak.net.tr` A kaydı **proxy kapalı** (gri bulut). `CLOUDFLARE_API_TOKEN` ve
   `CERTBOT_EMAIL` verilince certbot sertifikayı alır; verilmezse motorlar kendinden imzalı sertifikayla açılır.
6. VDS sağlayıcısında `mail.kocak.net.tr` için **PTR** kaydı ve dışarı 25 portunun açık olduğu doğrulanmalı.

İlk girişte `SUPERADMIN_EMAIL` / `SUPERADMIN_PASSWORD` ile süper admin oluşur.

## Jenkins

`Jenkinsfile` PostForge'un düzenini izler: elle tetik, `BRANCH` parametresi, `.env` Secret file
credential'dan (`mailforge-env`), testler Docker içinde. Compose komutları `-f` vermez;
modülleri `.env` içindeki `COMPOSE_FILE` seçer.

- **Tests**: `ci/maven-verify.sh backend gateway` (Testcontainers dahil), `ci/node-check.sh frontend`
  (`vue-tsc` + Vitest), `ci/engine-check.sh` (üretilen Postfix ve Dovecot ayarını doğrular).
- **Deploy app**: backend, gateway, panel her dağıtımda güncellenir.
- **Deploy engine**: Postfix, Rspamd, Dovecot yalnız `engine/` değiştiğinde, `DEPLOY_ENGINE`
  işaretlendiğinde ya da biri çalışmıyorsa yeniden başlar.
- **Smoke test**: `ci/smoke.sh` backend sağlığını, paneli ve kurulu modüllerin portlarını (587, 465, 25, 993) yoklar.

## PostForge ile kullanım

1. **Elle:** MailForge panelinde *SMTP kimlikleri → Kimlik oluştur*. PostForge'da *Gönderici
   hesapları → MailForge* hazır ayarını seç, `mf-…` kullanıcı adını ve bir kez gösterilen şifreyi yapıştır.
   IMAP bounce alanları boş kalır.
2. **Otomatik:** PostForge `X-Service-Token` ile
   `POST /api/admin/integrations/postforge/provision` çağırır
   (`orgId`, `orgName`, `domain`, isteğe bağlı limitler). Yanıttaki `senderAccount`, PostForge'un
   `SenderAccountRequest` alanlarıyla birebir aynıdır; `domain.records` müşteriye gösterilecek DNS kayıtlarıdır.

Teslim olayları kiracının webhook adresine POST edilir:

```
X-MailForge-Event-Id: evt_123
X-MailForge-Timestamp: 1797845445
X-MailForge-Signature: sha256=HMAC_SHA256(secret, timestamp + "." + body)

{"id":"evt_123","type":"delivery.sent","messageId":"<Message-ID>","queueId":"...","recipient":"...",
 "status":"SENT","dsn":"2.0.0","detail":"250 ...","sender":"...","smtpUsername":"mf-...","occurredAt":"..."}
```

`type`: `delivery.sent`, `delivery.deferred`, `delivery.bounced`, `delivery.expired`.

CRM için referans mimarideki sözleşme: `GET /api/admin/billing/organizations`,
`PUT /api/admin/billing/organizations/{orgId}/suspend`.

## Geliştirme

```
cd backend && mvn verify          # Docker gerekir (Testcontainers)
cd gateway && mvn verify
cd frontend && npm ci && npm run dev   # /api → localhost:8080
```

Şema Flyway ile yönetilir (`backend/src/main/resources/db/migration`). Motorların okuduğu
görünümlerin (`mail_inbox_domain`, `mail_mailbox`, `mail_alias_map`, `mail_sender_login`) sütun
adları korunmalı; motor ayarları tablolara değil bu görünümlere bağlıdır.
