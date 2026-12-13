# Vehicle Inspection Service

Aplikasi **Fullstack Technical Test** untuk pencatatan inspeksi kendaraan, validasi checklist, transisi status, sinkronisasi data klien, dan audit perubahan. Kontrak REST API menggunakan base path `/api/v1` dan format JSON `snake_case`.

## 1. Gambaran Umum dan Arsitektur

```text
React + TypeScript (Vite)
          │
          │ HTTP/JSON (snake_case)
          ▼
Java 21 + Quarkus REST API
    ┌─────┴──────────┐
    ▼                ▼
PostgreSQL        MongoDB
Transaksi         Audit append-only
```

Komponen utama:

- **Frontend** — React + TypeScript dan Vite untuk form inspeksi kendaraan. Frontend berkomunikasi dengan backend melalui REST API dan mempertahankan format field `snake_case`.
- **Backend** — Java 21 dan Quarkus dengan REST Jackson, Hibernate ORM with Panache, JDBC PostgreSQL, MongoDB Client, Flyway, SmallRye OpenAPI, SmallRye Health, Hibernate Validator, serta JSON Logging.
- **PostgreSQL** — menyimpan data transaksional pada tabel `vehicles`, `inspections`, dan `inspection_items`. Flyway menjalankan migrasi otomatis ketika backend dimulai. Migrasi awal berada di `backend/src/main/resources/db/migration/V1.0.0__Init.sql` dan memasukkan 20 kendaraan awal bertipe `CAR` dengan ID `1`–`20`.
- **MongoDB** — menyimpan koleksi `audit_logs` yang bersifat *append-only*. Audit dibuat untuk pembuatan, pembaruan, transisi status, dan sinkronisasi. Hasil sinkronisasi `DUPLICATE` tidak menambah audit baru.
- **Docker Compose** — `backend/docker-compose.yaml` membangun dan menjalankan backend bersama PostgreSQL dan MongoDB. Setiap layanan memiliki health check, sedangkan data database disimpan pada persistent volume. Backend tersedia di `http://localhost:8080`.

> **Catatan versi:** `pom.xml` saat ini mengunci Quarkus `4.0.2`. Struktur aplikasi dan API mengikuti pola Quarkus 3.x/Java 21, tetapi gunakan versi pada `pom.xml` sebagai sumber kebenaran saat membangun aplikasi.

## 2. Struktur Direktori

```text
.
├── backend/
│   ├── src/main/java/              # Resource, service, repository, entity, dan DTO
│   ├── src/main/resources/         # Konfigurasi, checklist, dan migrasi Flyway
│   ├── src/test/java/              # Tes integrasi @QuarkusTest + REST Assured
│   ├── src/main/docker/            # Dockerfile bawaan Quarkus
│   ├── docker-compose.yaml         # Backend, PostgreSQL, dan MongoDB
│   ├── DockerFile.yaml             # Multi-stage build Maven + Java 21
│   ├── .dockerignore
│   ├── .env.example                # Contoh konfigurasi development
│   ├── .env                        # Konfigurasi lokal; tidak di-commit
│   ├── mvnw
│   └── pom.xml
├── frontend/
│   ├── src/                        # Halaman, komponen UI, API client, dan types
│   ├── public/
│   ├── package.json
│   └── vite.config.ts
├── script/
│   └── seed_via_api.py             # Seeder inspeksi melalui endpoint sync
├── SUBMISSION.md                   # Checklist verifikasi, arsitektur, dan benchmark
└── README.md
```

Nama direktori seeder yang digunakan repository saat ini adalah `script/`. File Compose berada di dalam `backend/` agar build context, Dockerfile, dan konfigurasi `.env` backend berada dalam satu lokasi.

## 3. Prasyarat dan Variabel Lingkungan

### Tool yang dibutuhkan

- Java 21
- Maven Wrapper dari repository (`backend/mvnw`)
- Node.js dan npm
- Docker Engine atau Docker Desktop
- Docker Compose v2 (`docker compose`)
- Python 3.8+ untuk menjalankan seeder

Periksa instalasi:

```bash
java -version
docker --version
docker compose version
node --version
npm --version
python3 --version
```

### Variabel lingkungan

Untuk penggunaan lokal, buat file konfigurasi pribadi dari contoh konfigurasi dan jangan memasukkan `.env` yang berisi kredensial nyata ke Git:

```bash
cp backend/.env.example backend/.env
```

File `backend/.env.example` tersedia di repository. Konfigurasi development yang disediakan adalah:

```dotenv
QUARKUS_HTTP_PORT=8080

POSTGRES_DB=inspection_db
POSTGRES_USER=inspection_user
POSTGRES_PASSWORD=inspection_pass
QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5432/inspection_db
QUARKUS_DATASOURCE_USERNAME=inspection_user
QUARKUS_DATASOURCE_PASSWORD=inspection_pass

MONGO_INITDB_ROOT_USERNAME=admin
MONGO_INITDB_ROOT_PASSWORD=admin_pass
MONGO_DATABASE=inspection_audit
QUARKUS_MONGODB_CONNECTION_STRING=mongodb://admin:admin_pass@localhost:27017/inspection_audit?authSource=admin
QUARKUS_MONGODB_DATABASE=inspection_audit
```

Pastikan `.env` diabaikan Git:

```gitignore
.env
**/.env
!.env.example
!**/.env.example
```

Hostname database bergantung pada lokasi proses backend:

- Backend berjalan langsung di host: gunakan `localhost` seperti nilai dalam `backend/.env`.
- Backend berjalan di jaringan Docker Compose: gunakan service name `postgres` dan `mongodb`.

Pada service `backend`, bagian `environment` di `docker-compose.yaml` meng-override URL `localhost` dari `env_file`, sehingga container menggunakan hostname internal Compose. Variabel `${...}` dibaca dari `backend/.env` ketika Compose dijalankan dari direktori `backend`.

## 4. Menjalankan dengan Docker Compose

### Menyalakan seluruh layanan

Salin konfigurasi lingkungan terlebih dahulu:

```bash
cp backend/.env.example backend/.env
```

Dari direktori backend:

```bash
cd backend
docker compose up --build
```

Atau dari root repository:

```bash
docker compose -f backend/docker-compose.yaml up --build
```

Untuk menjalankan di background:

```bash
cd backend
docker compose up -d --build
```

Periksa hasil interpolasi `.env`, status, dan log layanan:

```bash
docker compose config
docker compose ps
docker compose logs -f
```

Compose menjalankan:

- Backend Quarkus: `localhost:8080`
- PostgreSQL: `localhost:5432`
- MongoDB: `localhost:27017`

Backend dibangun menggunakan `backend/DockerFile.yaml`. Dockerfile multi-stage memakai image Maven 3.9.16 dengan Java 21 untuk build dan Eclipse Temurin Java 21 JRE untuk runtime. Image runtime memasang `curl` untuk health check backend.

URL verifikasi:

- API utama: <http://localhost:8080>
- Health: <http://localhost:8080/q/health>
- Readiness: <http://localhost:8080/q/health/ready>
- OpenAPI: <http://localhost:8080/q/openapi>
- Swagger UI saat diaktifkan: <http://localhost:8080/q/swagger-ui>

Tes cepat:

```bash
curl http://localhost:8080/q/health
curl http://localhost:8080/api/v1/vehicles
```

Hentikan layanan dengan:

```bash
docker compose down
```

Untuk sekaligus menghapus volume development:

```bash
docker compose down -v
```

> `down -v` menghapus data PostgreSQL dan MongoDB pada volume Docker.

## 5. Menjalankan Secara Manual untuk Development

### 5.1 Menjalankan PostgreSQL dan MongoDB

Cara paling sederhana adalah menggunakan service database dari Compose:

```bash
cd backend
docker compose up -d postgres mongodb
docker compose ps
```

Jika dijalankan dari root repository:

```bash
docker compose -f backend/docker-compose.yaml up -d postgres mongodb
```

Database lokal non-Docker juga dapat digunakan selama URL, username, password, dan nama database sesuai dengan konfigurasi backend.

Flyway berjalan otomatis saat Quarkus dimulai melalui konfigurasi:

```properties
quarkus.flyway.migrate-at-start=true
```

Migrasi akan membuat tabel transaksi dan memasukkan 20 kendaraan awal jika schema masih kosong.

### 5.2 Menjalankan backend Quarkus

```bash
cd backend
./mvnw quarkus:dev
```

Backend tersedia di:

```text
http://localhost:8080
```

Jalankan seluruh tes otomatis:

```bash
cd backend
./mvnw test
```

Suite tes integrasi menggunakan JUnit 5, `@QuarkusTest`, dan REST Assured. PostgreSQL serta MongoDB harus tersedia sesuai konfigurasi test.

### 5.3 Menjalankan frontend React + TypeScript

```bash
cd frontend
npm install
VITE_API_URL=http://localhost:8080 npm run dev
```

Frontend development tersedia secara default di:

```text
http://localhost:5173
```

Alternatifnya, buat `frontend/.env.local`:

```dotenv
VITE_API_URL=http://localhost:8080
```

Kemudian jalankan:

```bash
cd frontend
npm run dev
```

Perintah pemeriksaan frontend:

```bash
npm run lint
npm run build
```

## 6. Seeding Data dan Endpoint Utama

### Seeding melalui REST API

Seeder hanya menggunakan Python standard library dan mengirim batch ke endpoint sinkronisasi.

Dari root repository:

```bash
python3 script/seed_via_api.py --count 50000
```

Contoh dengan URL dan ukuran batch eksplisit:

```bash
python3 script/seed_via_api.py \
  --count 1000 \
  --base-url http://localhost:8080 \
  --batch-size 100
```

Parameter penting:

| Parameter | Default | Keterangan |
|---|---:|---|
| `--count` | `50000` | Jumlah inspeksi yang dibuat |
| `--base-url` | `http://localhost:8080` | Base URL backend |
| `--batch-size` | `200` | Jumlah item per request sync |
| `--submitted-ratio` | `0.9` | Proporsi data berstatus `SUBMITTED` |
| `--seed` | `42` | Seed random agar data deterministik |

Pastikan backend aktif dan 20 kendaraan awal sudah tersedia sebelum menjalankan seeder.

### Ringkasan endpoint

Base path:

```text
/api/v1
```

| Method | Endpoint | Fungsi |
|---|---|---|
| `GET` | `/api/v1/vehicles` | Mengambil 20 kendaraan awal |
| `POST` | `/api/v1/inspections` | Membuat inspeksi berstatus `DRAFT` |
| `PUT` | `/api/v1/inspections/{id}` | Memperbarui inspeksi dengan optimistic locking |
| `GET` | `/api/v1/inspections/{id}` | Mengambil detail inspeksi |
| `GET` | `/api/v1/inspections` | Daftar inspeksi dengan filter dan pagination |
| `POST` | `/api/v1/inspections/{id}/transition` | Melakukan transisi status |
| `POST` | `/api/v1/inspections/sync` | Sinkronisasi batch per item |
| `GET` | `/api/v1/inspections/{id}/audit` | Mengambil audit log dari MongoDB |

Contoh pagination dan filter:

```bash
curl "http://localhost:8080/api/v1/inspections?status=SUBMITTED&vehicle_id=1&page=1&limit=20"
```

Format respons sukses:

```json
{
  "success": true,
  "message": "Inspection retrieved successfully",
  "data": {},
  "errors": null
}
```

Format respons error:

```json
{
  "success": false,
  "message": "Validation failed",
  "data": null,
  "errors": [
    {
      "field": "items[0].condition",
      "reason": "Invalid condition"
    }
  ]
}
```

Properti bernilai `null` dapat tidak diserialisasi oleh konfigurasi Jackson/DTO saat ini.

## 7. Catatan Teknis Penting

### Aturan bisnis R1–R7

- **R1 — Referensi valid:** `vehicle_id` harus tersedia. Setiap `point_code` harus terdaftar pada checklist tipe `CAR`, tidak boleh duplikat, dan `condition` harus salah satu dari `GOOD`, `MINOR_DAMAGE`, `MAJOR_DAMAGE`, atau `NOT_INSPECTABLE`.
- **R2 — Kendaraan tanpa kunci:** jika `has_key=false`, titik ENGINE (`ENG_STARTUP` dan `ENG_BAY`) wajib menggunakan `NOT_INSPECTABLE`.
- **R3 — Bukti kondisi:** `NOT_INSPECTABLE` wajib memiliki `note`; `MAJOR_DAMAGE` wajib memiliki minimal satu `photo_refs` non-kosong.
- **R4 — Transisi status:** transisi yang diizinkan adalah `DRAFT → SUBMITTED`, `SUBMITTED → RECHECK`, `RECHECK → SUBMITTED`, dan `SUBMITTED → APPROVED`. Transisi ilegal menghasilkan HTTP `409`.
- **R5 — Checklist lengkap:** transisi menuju `SUBMITTED` hanya dapat dilakukan jika seluruh 14 titik inspeksi tipe `CAR` tersedia.
- **R6 — Update dan optimistic locking:** hanya inspeksi `DRAFT` atau `RECHECK` yang dapat diperbarui. Request update harus membawa `version` terbaru; stale version menghasilkan HTTP `409`. Status `APPROVED` bersifat final.
- **R7 — Audit:** pembuatan, pembaruan, transisi, `SYNC_CREATED`, dan `SYNC_UPDATED` dicatat ke MongoDB. Sinkronisasi identik menghasilkan `DUPLICATE` tanpa audit tambahan.

### Sinkronisasi batch

Setiap item pada `POST /api/v1/inspections/sync` diproses secara independen dan menghasilkan salah satu status:

- `CREATED`
- `DUPLICATE`
- `UPDATED`
- `CONFLICT`
- `REJECTED`

Item tidak valid tidak menggagalkan item valid lainnya dalam batch yang sama.

### Logging dan `request_id`

Backend menggunakan JSON Logging agar log mudah diproses oleh log collector. Untuk lingkungan produksi, setiap request sebaiknya membawa atau menghasilkan `request_id`, menyimpannya pada MDC, mengembalikannya melalui response header, dan meneruskannya ke audit metadata agar request HTTP dapat ditelusuri hingga PostgreSQL/MongoDB.

Implementasi saat ini sudah mengaktifkan JSON console logging, tetapi filter korelasi `request_id` khusus belum tersedia di source backend. Tambahkan filter request/response sebelum mengandalkan korelasi lintas layanan pada production.

### Dokumentasi tambahan

Lihat [`SUBMISSION.md`](SUBMISSION.md) untuk:

- langkah verifikasi submission;
- status endpoint dan aturan bisnis;
- hasil benchmark sebelum/sesudah index;
- asumsi implementasi;
- risiko dan refleksi teknis.
