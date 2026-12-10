<p align="right">
  <a href="./README.md"><img src="https://img.shields.io/badge/EN-English-555555?style=flat-square" height="20" alt="English" /></a>
  <img src="https://img.shields.io/badge/TR-aktif-0A66C2?style=flat-square" height="20" alt="Türkçe" />
</p>

# Barber Reservation

Çoklu dükkan (multi-tenant) ve çoklu çalışan (berber/usta) destekli, uçtan uca berber randevu yönetim sistemi. Müşteriler dükkana özel bağlantıdan (`/:slug`) usta ve uygun saat seçerek randevu alabilir ya da iptal koduyla randevusunu iptal edebilir; berberler ise yönetim panelinden (`/:slug/admin`) günlük zaman çizelgesini, aylık takvimi, çalışma saatlerini, çalışanları, kara listeyi ve dükkan ayarlarını yönetir.

Backend Java 21 + Spring Boot 4.1.1 REST API olarak, frontend React 19 + TypeScript + Vite + Tailwind CSS v4 tek sayfalık uygulama (SPA) olarak geliştirilmiştir.

## Özellikler

**Müşteri tarafı**
- Dükkana özel adres (`/:slug`), dükkana özel kapak fotoğrafı ve dinamik sayfa başlığı
- Kök adres (`/`) `VITE_DEFAULT_SHOP_SLUG` tanımlıysa ilgili dükkana yönlenir, tanımlı değilse açılış ekranı gösterir
- Aktif çalışan (usta) seçimi (`PublicBarberResponse` üzerinden; çalışan telefon numaraları müşteriye açılmaz) ve seçilen güne ait müsait saatlerin listelenmesi
- Hizmet seçimi ile randevu oluşturma ve üretilen PNR / iptal kodu ile tek tıkla randevu iptali
- Mobil uyumlu (responsive) arayüz
- Twilio WhatsApp API üzerinden randevu onay ve otomatik hatırlatma mesajları

**Berber / yönetici tarafı (`/:slug/admin`)**
- JWT tabanlı giriş, `/auth/me` profil doğrulaması ve geçersiz oturumda (401) otomatik olarak dükkanın müşteri sayfasına yönlendirme
- **Günlük Zaman Çizelgesi:** Tarih (`Dün`, `Bugün`, `Yarın` ve gün adı gösterimi) ve çalışan filtresi, özet kartlar (`Onaylı Randevular`, `Boş Slotlar`, `İptal`), randevu durumu güncelleme (`CONFIRMED`, `CANCELLED`, `COMPLETED`), müşteriyi kara listeye alma
- **Takvim:** Tarih aralığına göre aylık randevu ve slot özeti, gün detayı görünümü
- **Çalışma Saatleri (Slot Yönetimi):** Tekli slot oluşturma, tek çalışan için günlük toplu slot üretme (`/admin/generate`), tüm aktif çalışanlar için tarih aralığında tek tıkla toplu slot üretme (`/admin/generate-all`), tekil slot silme (randevu ilişkisi varsa güvenli pasife alma) ve boş slotları temizleyerek günü kapatma
- **Çalışanlar (Usta Yönetimi):** Çalışan ekleme, düzenleme, aktif/pasif yapma, varsayılan çalışma saatleri / slot süresi / haftalık izin günü ve tarih aralıklı izin tanımlama (ileri tarihli çakışan randevular için kontrollü iptal), silme (ileri tarihli aktif randevuları iptal ederek soft-delete)
- **Kara Liste:** Normalize edilmiş Türk mobil telefon formatıyla kara listeye ekleme, listeleme ve engel kaldırma
- **Ayarlar:** Dükkan adı, telefon, adres güncelleme, dükkan açık/kapalı durumu ve yönetici kullanıcı adı / parola güncelleme (yeni JWT üretir)

**Platform yönetimi (Çoklu dükkan / Onboarding)**
- `X-Platform-Key` başlığıyla korunan platform uç noktaları üzerinden yeni dükkan + yönetici + ilk çalışan oluşturma ve dükkana özel kapak fotoğrafı (`coverImageUrl`) tanımlama (dükkan yöneticileri kapak fotoğrafını değiştiremez)

**Otomatik görevler (`Europe/Istanbul`)**
- Her gün `03:00`'te tarihi geçmiş ve boş kalmış slotlar temizlenir (`TimeSlotCleanupTask`).
- Her gün `19:00`'da ertesi günkü randevular için hatırlatma gönderilir (`WhatsAppReminderScheduler`).
- 5 dakikada bir çalışan görevler randevuya 2 saat ve 30 dakika kalan müşterilere hatırlatma gönderir; her hatırlatma ayrı bayrakla takip edilerek mükerrer gönderim engellenir.

## Teknolojiler

| Katman | Teknolojiler |
| :--- | :--- |
| Backend | Java 21, Spring Boot 4.1.1, Spring Web, Spring Data JPA (Hibernate), Spring Security, Bean Validation |
| Kimlik doğrulama ve güvenlik | JWT (`jjwt 0.12.6`), BCrypt, `X-Platform-Key` API anahtarı, IP tabanlı Rate Limiting |
| Veritabanı | PostgreSQL |
| Dokümantasyon | `springdoc-openapi` 3.1.1 (Swagger UI) |
| Bildirim | Twilio WhatsApp API |
| Frontend | React 19, TypeScript, Vite 8, React Router 7, Axios, Tailwind CSS v4 |
| Araçlar | Maven Wrapper (`mvnw`), Docker (PostgreSQL için), Git |

## Veri Modeli

- **Shop**: Dükkan adı, benzersiz `slug`, telefon, adres, `coverImageUrl` ve `isActive` durumu
- **Admin**: Bir dükkana bağlı yönetici hesabı (BCrypt parolalı)
- **Barber**: Bir dükkana bağlı çalışan/usta; uzmanlık, telefon, varsayılan başlangıç/bitiş saati, slot süresi, haftalık izin günü (`dayOff`), tarih aralıklı izin (`leaveStartDate`/`leaveEndDate`), `active` ve `deleted` alanları
- **TimeSlot**: Dükkan ve çalışana bağlı tarih, başlangıç ve bitiş saati; `booked` ve `active` alanları. `(barber_id, slot_date, start_time)` üzerinde benzersizlik kısıtı ve `(shop_id, slot_date)`, `(barber_id, slot_date)` indeksleri bulunur.
- **Appointment**: Dükkan, çalışan ve slota bağlı müşteri adı, normalize telefon, hizmet türü, durum (`CONFIRMED`, `CANCELLED`, `COMPLETED`), benzersiz iptal kodu ve hatırlatma bayrakları
- **Blacklist**: Dükkan bazında engellenen müşteri telefonları (`(shop_id, customer_phone)` benzersizlik kısıtı), engelleme sebebi ve tarihi

## API Özeti

Tüm uç noktalar `/api/v1` altındadır. Ayrıntılar `dev` profilinde aktif olan Swagger UI üzerinden görülebilir.

| Alan | Yöntem ve yol | Erişim |
| :--- | :--- | :--- |
| Sistem sağlığı | `GET /health` | Herkese açık (`SELECT 1` DB kontrolü) |
| Kimlik doğrulama | `POST /auth/login` | Herkese açık |
| Oturum profili | `GET /auth/me` | JWT gerekli |
| Dükkan bilgisi | `GET /shops/slug/{slug}`, `GET /shops/{shopId}/barbers` | Herkese açık |
| Müsait slotlar | `GET /slots/available` | Herkese açık |
| Randevu alma / iptal | `POST /appointments`, `DELETE /appointments/cancel/{cancellationCode}` | Herkese açık |
| Dükkan yönetimi | `PUT /shops/{shopId}`, `PATCH /shops/{shopId}/status` | JWT gerekli |
| Randevu yönetimi | `GET /admin/appointments`, `GET /admin/appointments/range`, `PATCH /admin/appointments/{id}/status` | JWT gerekli |
| Slot yönetimi | `GET /admin/slots`, `POST /admin/slots`, `POST /admin/generate`, `POST /admin/generate-all`, `DELETE /admin/slots/{id}`, `DELETE /admin/slots/by-date/{shopId}/{date}` | JWT gerekli |
| Çalışan yönetimi | `GET /admin/barbers`, `POST /admin/barbers`, `PUT /admin/barbers/{barberId}`, `PATCH /admin/barbers/{barberId}/status`, `PUT /admin/barbers/{barberId}/schedule`, `DELETE /admin/barbers/{barberId}` | JWT gerekli |
| Kara liste | `GET /admin/blacklist`, `POST /admin/ban-customer`, `DELETE /admin/blacklist/{id}` | JWT gerekli |
| Yönetici güvenliği | `PUT /admin/{adminId}/security` | JWT gerekli |
| Platform yönetimi | `POST /platform/shops`, `PATCH /platform/shops/{shopId}/cover-image` | `X-Platform-Key` gerekli |

## Kurulum ve Çalıştırma

### Gereksinimler
- Java 21
- Node.js (güncel LTS) ve npm
- Docker (PostgreSQL'i hızlıca ayağa kaldırmak için) ya da yerel bir PostgreSQL
- İsteğe bağlı: WhatsApp bildirimleri için Twilio hesabı

### 1. Veritabanı

Varsayılan yapılandırma `localhost:5433` portundaki `barberdb` veritabanını bekler (yerel `dev` profili varsayılan parola olarak `barberpassword` kullanır):

```bash
docker run --name barber-postgres \
  -e POSTGRES_DB=barberdb \
  -e POSTGRES_USER=barberuser \
  -e POSTGRES_PASSWORD=barberpassword \
  -p 5433:5432 \
  -d postgres
```

### 2. Backend profilleri ve ortam değişkenleri

Ana `application.properties` dosyası canlıya güvenli (fail-safe) varsayılanlarla gelir (`spring.jpa.hibernate.ddl-auto=validate`, Swagger kapalı, başlangıç seed kapalı ve varsayılan aktif profil atanmaz).

- **Geliştirme profili (`dev`):** Yerel geliştirme için `SPRING_PROFILES_ACTIVE=dev` kullanın (`ddl-auto=update`, Swagger UI açık, ilk veri seed açık, yerel geliştirme için varsayılan veritabanı parolası, JWT gizli anahtarı ve platform API anahtarı tanımlı).
- **Canlı profil (`prod`):** `SPRING_PROFILES_ACTIVE=prod` ile çalıştırın ve aşağıdaki ortam değişkenlerini tanımlayın:

| Değişken | Açıklama |
| :--- | :--- |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC bağlantı adresi |
| `SPRING_DATASOURCE_USERNAME` | Veritabanı kullanıcı adı |
| `SPRING_DATASOURCE_PASSWORD` | Veritabanı parolası |
| `JWT_SECRET` | En az 32 bayt uzunluğunda JWT imzalama anahtarı |
| `PLATFORM_API_KEY` | `/api/v1/platform/**` uç noktaları için platform anahtarı (`X-Platform-Key`) |
| `CORS_ALLOWED_ORIGINS` | İzin verilen frontend adresleri (virgülle ayrılmış) |
| `APP_RATE_LIMIT_TRUST_PROXY` | Ters proxy arkasında `X-Forwarded-For` okumak için `true` |
| `TWILIO_ACCOUNT_SID` | İsteğe bağlı Twilio Account SID |
| `TWILIO_AUTH_TOKEN` | İsteğe bağlı Twilio Auth Token |
| `TWILIO_WHATSAPP_FROM` | Gönderici numara (`whatsapp:+...`) |
| `TWILIO_CONTENT_SID` | Twilio onaylı şablon Content SID |

Twilio bilgileri tanımlı değilse uygulama yine çalışır; yalnızca WhatsApp mesajları gönderilmez ve hata günlüğe yazılır.

### 3. Backend'i çalıştırma

**Linux / macOS:**
```bash
cd barber-backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

**Windows PowerShell:**
```powershell
cd barber-backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

- API: `http://localhost:8080`
- Sağlık kontrolü: `http://localhost:8080/api/v1/health`
- Swagger UI (`dev` profilinde): `http://localhost:8080/swagger-ui/index.html`

İlk açılışta (`dev` profilinde) veritabanında hiç dükkan yoksa örnek bir dükkan (`slug`: `Admin-Shop`), varsayılan yönetici (`admin` / `12345678`) ve bir varsayılan çalışan (`Baş Berber`) otomatik oluşturulur. İlk girişten sonra yönetim panelindeki **Ayarlar** sayfasından kullanıcı adı ve parolayı mutlaka değiştirin.

### 4. Frontend'i çalıştırma

```bash
cd barber-frontend
npm install
npm run dev
```

İsteğe bağlı frontend ortam değişkenleri:
- `VITE_API_URL`: Backend API kök adresi (varsayılan: `http://localhost:8080/api/v1`)
- `VITE_DEFAULT_SHOP_SLUG`: Tanımlanırsa `/` adresi otomatik bu dükkana yönlenir

Arayüz `http://localhost:5173` adresinde açılır:
- Müşteri sayfası: `http://localhost:5173/Admin-Shop`
- Yönetim paneli: `http://localhost:5173/Admin-Shop/admin`

## Güvenlik ve Performans Notları

- Parolalar BCrypt ile hash'lenerek saklanır; oturumlar stateless JWT ile doğrulanır ve tüm yönetim uç noktalarında dükkan bazlı yetki kontrolü (`CurrentAdminService`) uygulanır.
- Platform uç noktaları `X-Platform-Key` başlığıyla sabit zamanlı karşılaştırma üzerinden korunur.
- IP tabanlı hız sınırlama (`RateLimitFilter`): giriş `10/dk`, randevu iptali `10/dk`, randevu oluşturma `20/dk`, platform uç noktaları `10/dk`.
- Randevu oluşturma, iptal, durum güncelleme ve toplu slot üretiminde karamsar kilitleme (`PESSIMISTIC_WRITE`) ile eşzamanlılık ve çifte rezervasyon engellenir.
- Müşteri uç noktaları çalışan telefon numaralarını döndürmez (`PublicBarberResponse`).
- Tüm zaman ve tarih hesaplamaları `Europe/Istanbul` saat diliminde yapılır.

## Geliştirme Planı

- Canlı dağıtım dosyaları (`Dockerfile` / Docker Compose, SPA yönlendirme kuralları) ve Flyway veritabanı migrasyonları
- Birim ve entegrasyon testlerinin genişletilmesi
- Canlı WhatsApp Business şablonları ve olay tabanlı (`AFTER_COMMIT`) bildirim iyileştirmeleri
- Dükkana özel logo ve favicon desteği
