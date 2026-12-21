# MailForge — Dağıtım (Jenkins + Portainer)

Her şey iki arayüzden yönetilir:

- **Jenkins `mailforge`** job'u: dağıtım (build, test, deploy, smoke test).
- **Jenkins `mailforge-ops`** job'u: işlemler menüsü (durum, log, yeniden başlatma, posta kuyruğu,
  veritabanı yedeği, sır üretme, eski kutuları kopyalama, Poste.io'yu durdurma ve geri dönüş).
- **Portainer**: konteynerleri izleme, log okuma, gerekirse yeniden başlatma.

Sunucu terminali yalnız Portainer hiç kurulu değilse bir kez gerekir (Adım 1).

---

## Adım 0 — Kodu `main`'e al

GitHub → `yusufkocak1/mailforge` → Pull requests → **#1** → *Ready for review* → **Merge pull request**.
Jenkins job'ları varsayılan olarak `main` branch'ini dağıtır.
(PostForge'daki MailForge hazır ayarı için `yusufkocak1/postforge` #1'i de aynı şekilde birleştirebilirsin.)

## Adım 1 — Portainer (zaten kuruluysa atla)

**Sunucuda bir kez çalıştır:**

```bash
docker volume create portainer_data
docker run -d --name portainer --restart=always \
  --network proxy \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -v portainer_data:/data \
  portainer/portainer-ce:lts
```

**Nginx Proxy Manager'da:** Proxy Hosts → Add Proxy Host

| Alan | Değer |
|---|---|
| Domain Names | `portainer.kocak.net.tr` |
| Scheme / Forward Hostname / Port | `http` / `portainer` / `9000` |
| Websockets Support | Açık (konsol için) |
| SSL | Request a new SSL Certificate, Force SSL, HTTP/2 |

`https://portainer.kocak.net.tr` adresini aç ve **5 dakika içinde** admin kullanıcısını oluştur.
Gecikirsen Portainer güvenlik için kapanır: Portainer'ı başka bir yoldan yeniden başlatman gerekir
(bu bir kerelik terminal işi: `docker restart portainer`).
İlk ekranda **Get Started** → `local` ortamı.

## Adım 2 — Jenkins: işlemler job'u (`mailforge-ops`)

Jenkins → **New Item** → ad: `mailforge-ops` → **Pipeline** → OK.

| Alan | Değer |
|---|---|
| Pipeline → Definition | Pipeline script from SCM |
| SCM | Git |
| Repository URL | `https://github.com/yusufkocak1/mailforge.git` |
| Credentials | `github-token` (PostForge için tanımlı olan) |
| Branch Specifier | `*/main` |
| Script Path | `ci/ops.Jenkinsfile` |

Save → **Build Now** (ilk koşu yalnız parametreleri tanıtır, `STATUS` çalışır; MailForge henüz yoksa
kırmızı biter, sorun değil). Bundan sonra buton **Build with Parameters** olur.

## Adım 3 — Sırları üret

`mailforge-ops` → Build with Parameters → **ACTION = `GENERATE_SECRETS`** → Build.
Build'e tıkla → **Console Output**. Çıktıdaki altı satırı kopyala.
Ardından build sayfasında sol menüden **Delete build** ile o koşuyu sil (log sırları içeriyor).

## Adım 4 — `.env` dosyasını hazırla (kendi bilgisayarında)

Bir metin düzenleyicide `mailforge.env` adıyla kaydet:

```
COMPOSE_FILE=docker-compose.yml:compose.smtp.yml:compose.inbox.yml
MODULES=smtp,inbox

MAIL_HOSTNAME=mail.kocak.net.tr
PANEL_BASE_URL=https://mailforge.kocak.net.tr

DB_PASSWORD=<Adım 3>
DB_READER_PASSWORD=<Adım 3>
JWT_SECRET=<Adım 3>
SECRET_ENC_KEY=<Adım 3>
SERVICE_TOKEN=<Adım 3>
SUPERADMIN_EMAIL=yusuf@kocak.net.tr
SUPERADMIN_PASSWORD=<Adım 3>

CERTBOT_EMAIL=yusuf@kocak.net.tr
CLOUDFLARE_API_TOKEN=<Adım 5'te alacağın token>
```

- Yalnız SMTP: `COMPOSE_FILE=docker-compose.yml:compose.smtp.yml` ve `MODULES=smtp`.
- Yalnız gelen kutusu: `COMPOSE_FILE=docker-compose.yml:compose.inbox.yml` ve `MODULES=inbox`.
- Bu dosyayı şifre yöneticinde de sakla. `SECRET_ENC_KEY` kaybolursa DKIM anahtarları çözülemez.

**Eski Poste.io e-postalarını taşıyacaksan** (Adım 8, Yol B) ilk kurulum için dosyanın sonuna şunları ekle:

```
SMTP_PORT=2525
SUBMISSION_PORT=2587
SUBMISSIONS_PORT=2465
IMAPS_PORT=2993
```

## Adım 5 — Cloudflare

1. DNS → Records:
   - `mailforge` → A → sunucu IP → Proxy **açık** (turuncu bulut)
   - `mail` → A → sunucu IP → Proxy **kapalı** (gri bulut; posta trafiği Cloudflare'den geçmez)
2. My Profile → API Tokens → Create Token → **Edit zone DNS** şablonu →
   Zone Resources: `kocak.net.tr` → Create. Token'ı `.env`'deki `CLOUDFLARE_API_TOKEN` satırına yaz.
3. VDS sağlayıcının panelinde sunucu IP'sinin **ters DNS (PTR)** kaydını `mail.kocak.net.tr` yap.

## Adım 6 — Jenkins: `.env` credential'ı

Manage Jenkins → **Credentials** → System → Global credentials → **Add Credentials**

| Alan | Değer |
|---|---|
| Kind | Secret file |
| File | `mailforge.env` |
| ID | `mailforge-env` (birebir böyle) |
| Description | MailForge .env |

`.env` değiştiğinde: aynı credential → **Update** → yeni dosyayı seç → Save, sonra Adım 9'daki gibi dağıt.

## Adım 7 — Jenkins: dağıtım job'u (`mailforge`)

New Item → ad: `mailforge` → **Pipeline** → OK. Adım 2'deki gibi doldur, yalnız
**Script Path = `Jenkinsfile`**. Save.

## Adım 8 — İlk kurulum ve Poste.io'dan geçiş

### Yol A — Eski e-postalar gerekmiyor

1. `mailforge-ops` → ACTION = **`STOP_OLD_SERVER`**, OLD_CONTAINER = Poste.io konteynerinin adı
   (Portainer → Containers listesinde görünen ad), **CONFIRM işaretli** → Build.
2. `mailforge` → **Build Now**. Bu ilk koşu `main`'i dağıtır; posta motorları henüz çalışmadığı için
   pipeline onları kendiliğinden başlatır. Sonraki dağıtımlarda buton **Build with Parameters** olur.
3. Console Output'un sonunda şunları görmelisin:
   ```
   ok: backend health
   ok: panel
   ok: submission 587
   ok: smtp 25
   ok: imaps 993
   ok: submissions 465
   ```

Poste.io kapalıyken gelen e-postalar kaybolmaz; gönderen sunucular birkaç dakika sonra yeniden dener.

### Yol B — Eski e-postalar taşınacak

1. `.env`'e test portlarını ekle (Adım 4), credential'ı güncelle.
2. `mailforge` → **Build Now**. Poste.io açık kalır, MailForge 2525/2587/2465/2993 portlarında çalışır.
3. MailForge panelinde kuruluşu, alan adını ve **aynı adreslerle** posta kutularını aç
   (her kutuya bir şifre ver).
4. Her kutu için `mailforge-ops` → ACTION = **`IMAPSYNC`**:
   MAILBOX = adres, OLD_PASSWORD = Poste.io şifresi, NEW_PASSWORD = MailForge şifresi,
   OLD_HOST ve OLD_PORT dokunma → Build. Tekrar çalıştırmak güvenli; yalnız eksikleri kopyalar.
5. Geçiş anı:
   - `.env`'den dört port satırını sil, credential'ı güncelle.
   - Her kutu için IMAPSYNC'i bir kez daha çalıştır (son fark).
   - `STOP_OLD_SERVER` (CONFIRM işaretli).
   - `mailforge` → Build with Parameters → **DEPLOY_ENGINE işaretli** → Build. Smoke test çıktısı Yol A'daki gibi olmalı.

### Geri dönüş

Sorun çıkarsa `mailforge-ops` → **`START_OLD_SERVER`** (CONFIRM işaretli): MailForge'un posta servisleri
durur, Poste.io yeniden açılır. Poste.io'nun verisini iki hafta silme.

## Adım 9 — Nginx Proxy Manager: panel

| Alan | Değer |
|---|---|
| Domain Names | `mailforge.kocak.net.tr` |
| Scheme / Forward Hostname / Port | `http` / `mailforge-frontend` / `80` |
| SSL | Let's Encrypt, Force SSL, HTTP/2 |

Poste.io'nun web paneli için açtığın proxy host varsa sil. Posta portları NPM'den geçmez.

## Adım 10 — İlk kullanım

1. `https://mailforge.kocak.net.tr` → `SUPERADMIN_EMAIL` / `SUPERADMIN_PASSWORD` ile gir.
2. Hesabım → İki adımlı doğrulamayı aç.
3. Kuruluşlar → Kuruluş oluştur → Yönet → Alan adları → ekle. Gösterilen kayıtları Cloudflare'e gir
   (DKIM ve doğrulama TXT kayıtları; Poste.io'nun eski DKIM kaydı çakışmaz, birkaç gün sonra silebilirsin)
   → **DNS'i kontrol et**.
4. SMTP kimlikleri → Kimlik oluştur. PostForge'da Gönderici hesapları → MailForge hazır ayarı.

---

## Günlük yönetim

| İhtiyaç | Nerede |
|---|---|
| Yeni sürümü yayınla | Jenkins `mailforge` → Build with Parameters |
| Posta motoru ayarı değişti | aynı, **DEPLOY_ENGINE** işaretli |
| Servisler çalışıyor mu | `mailforge-ops` → `STATUS` ya da Portainer → Containers |
| Bir servisin logu | `mailforge-ops` → `LOGS` + SERVICE, ya da Portainer → konteyner → **Logs** |
| Takılan servisi yeniden başlat | `mailforge-ops` → `RESTART` + SERVICE, ya da Portainer → **Restart** |
| Bekleyen e-postalar | `mailforge-ops` → `MAIL_QUEUE`; hemen yeniden denemek için `FLUSH_QUEUE` |
| Veritabanı yedeği | `mailforge-ops` → `BACKUP_DB` (son 14 yedek `mailforge_mailforge-backups` volume'unda) |
| `.env` değişti | Credential `mailforge-env` → Update → `mailforge` job'unu çalıştır |

**Otomatik gece yedeği:** `mailforge-ops` her gece 03:00 civarında kendiliğinden `BACKUP_DB` çalıştırır
(build listesinde `— BACKUP_DB` diye görünür); ayrıca ayar gerekmez. Bu zamanlayıcı job bir kez
çalıştıktan sonra (Adım 2'deki ilk koşu) devreye girer.

**Portainer'da dikkat:** Stacks altında `mailforge` "Limited" görünür; Jenkins tarafından yönetildiği
anlamına gelir. Stack'i Portainer'dan **Editor/Update** ile değiştirme; dağıtımı her zaman Jenkins yapar.
Konteyner yeniden başlatmak, log ve konsol kullanmak güvenlidir.
