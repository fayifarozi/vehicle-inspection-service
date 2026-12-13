# SUBMISSION

| Item | Isi |
|---|---|
| Nama kandidat | Fayifarozi |
| URL repository | https://github.com/fayifarozi/vehicle-inspection-service |
| Tag final | `v1.0-submission` |
| Tanggal selesai | 13 Desember 2026 |
| Total jam kerja (perkiraan jujur) | 21 jam |

## 1. Cara verifikasi

| Langkah | Perintah / URL |
|---|---|
| Siapkan environment | `cp backend/.env.example backend/.env` |
| Backend + database | `docker compose -f backend/docker-compose.yaml up --build` |
| API backend | `http://localhost:8080` |
| OpenAPI | `http://localhost:8080/q/openapi` |
| Health | `http://localhost:8080/q/health` |
| Readiness | `http://localhost:8080/q/health/ready` |
| Tes backend | `cd backend && ./mvnw test` |
| Seed data 50.000 inspeksi | `python3 script/seed_via_api.py --count 50000 --base-url http://localhost:8080` |
| Frontend | `cd frontend && npm install && VITE_API_URL=http://localhost:8080 npm run dev` |
| Frontend URL | `http://localhost:5173` |

> Jika menggunakan Podman, perintah `docker compose` dapat diteruskan ke `podman-compose`. Pastikan seluruh container berstatus sehat sebelum verifikasi endpoint.

## 2. Status fitur

| Item | Status | Catatan |
|---|---|---|
| E1 GET /api/v1/vehicles (20 kendaraan dari migrasi) | **Selesai** | Data awal kendaraan `CAR` dengan ID `1`–`20` dimasukkan oleh migrasi Flyway. |
| E2 POST /api/v1/inspections | **Selesai** | Membuat inspeksi `DRAFT`, version awal `1`, dan mengembalikan HTTP `201`. |
| E3 PUT /api/v1/inspections/{id} | **Selesai** | Mendukung update penuh item dan optimistic locking melalui `version`. |
| E4 GET /api/v1/inspections/{id} | **Selesai** | Mengembalikan detail inspeksi dan item; ID yang tidak ada menghasilkan `404`. |
| E5 GET /api/v1/inspections | **Selesai** | Mendukung filter `status`, `vehicle_id`, serta pagination `page` dan `limit`. |
| E6 POST /api/v1/inspections/{id}/transition | **Selesai** | Memvalidasi target, alur transisi, dan kelengkapan 14 titik sebelum `SUBMITTED`. |
| E7 POST /api/v1/inspections/sync | **Selesai** | Batch diproses per item dengan hasil `CREATED`, `DUPLICATE`, `UPDATED`, `CONFLICT`, atau `REJECTED`. |
| E8 GET /api/v1/inspections/{id}/audit | **Selesai** | Mengambil audit log MongoDB secara kronologis. |
| R1 point_code, condition, dan vehicle_id valid | **Selesai** | Memvalidasi kendaraan, kode titik, condition, dan duplikasi `point_code`. |
| R2 tanpa kunci, titik ENGINE wajib NOT_INSPECTABLE | **Selesai** | `ENG_STARTUP` dan `ENG_BAY` divalidasi ketika `has_key=false`. |
| R3 NOT_INSPECTABLE wajib note, MAJOR_DAMAGE wajib foto | **Selesai** | `note` dan minimal satu `photo_refs` non-kosong divalidasi. |
| R4 transisi status sah (selain itu 409) | **Selesai** | Transisi di luar alur yang diizinkan menghasilkan HTTP `409`. |
| R5 SUBMITTED hanya bila 14 titik terisi | **Selesai** | Error menunjukkan field `items.<POINT_CODE>` untuk setiap titik yang belum tersedia. |
| R6 hanya DRAFT/RECHECK yang bisa diubah, version basi ditolak (409) | **Selesai** | `APPROVED` bersifat final dan stale version menghasilkan HTTP `409`. |
| R7 audit log tercatat di MongoDB | **Selesai** | Mencatat create, update, transition, `SYNC_CREATED`, dan `SYNC_UPDATED`; `DUPLICATE` tidak menambah audit. |
| S1 sync: client_id baru, CREATED | **Selesai** | `client_id` baru menghasilkan record version `1`. |
| S2 sync: kirim ulang batch sama, DUPLICATE | **Selesai** | Payload identik bersifat idempoten dan tidak membuat audit tambahan. |
| S3 sync: base_version sesuai, UPDATED | **Selesai** | Update pada status yang dapat diedit menaikkan server version. |
| S4 sync: data basi atau APPROVED, CONFLICT | **Selesai** | Mengembalikan `server_version` dan `server_status`. Status `SUBMITTED` juga dikunci dari update sync. |
| S5 sync: satu item invalid, item lain tetap diproses | **Selesai** | Validasi item dikembalikan sebagai `REJECTED` tanpa menggagalkan item lain. |
| Health check memeriksa PostgreSQL dan MongoDB | **Selesai** | Compose memiliki health check PostgreSQL/MongoDB; backend diekspos melalui SmallRye Health dan menunggu kedua database sehat. |
| Migrasi database dan index | **Sebagian** | Flyway, PK/unique constraint, dan index MongoDB untuk audit tersedia; index performa tambahan PostgreSQL belum dibuat karena benchmark belum dilakukan. |
| Tes otomatis (minimal 4) | **Selesai** | Terdapat 12 integration test menggunakan JUnit 5, `@QuarkusTest`, dan REST Assured; hasil terakhir `12/12` lulus. |
| Frontend: halaman form inspeksi | **Selesai** | Mendukung create/detail, pemilihan kendaraan, checklist 14 titik, save draft, submit, validasi, dan error API. |
| Bonus (maksimal 1, sebutkan yang dikerjakan) | **Tidak** | Tidak mengklaim bonus agar fokus pada kontrak utama dan pengujian integrasi. |

## 3. Performa (sebelum dan sesudah)

Benchmark 50.000 data dan penambahan index performa PostgreSQL belum dilakukan. Nilai tidak diisi dengan estimasi agar hasil submission tetap dapat diverifikasi dan tidak menampilkan angka yang dibuat-buat.

| Query / endpoint | Sebelum (ms) | Sesudah (ms) | Perubahan | Ringkasan EXPLAIN |
|---|---:|---:|---|---|
| `GET /inspections?status=SUBMITTED&limit=20&page=1` | Belum diukur | Belum diukur | N/A | Belum menjalankan `EXPLAIN (ANALYZE)`. |
| `GET /inspections?status=SUBMITTED&limit=20&page=2000` | Belum diukur | Belum diukur | N/A | Belum menjalankan `EXPLAIN (ANALYZE)`. |

## 4. Refleksi

**Q1. Bagian mana dari implementasi Anda yang paling berisiko, dan mengapa?**

Sinkronisasi batch dan konsistensi audit merupakan bagian paling berisiko karena PostgreSQL dan MongoDB tidak berada dalam satu transaksi terdistribusi. Risiko lainnya adalah penggantian seluruh collection item Hibernate yang harus menjaga urutan delete/insert agar unique constraint `(inspection_id, point_code)` tidak dilanggar.

**Q2. Jika Anda punya satu hari tambahan, apa yang Anda perbaiki lebih dulu?**

Saya akan menjalankan benchmark 50.000 data, menganalisis query dengan `EXPLAIN (ANALYZE)`, lalu menambah index PostgreSQL berdasarkan hasil pengukuran. Setelah itu saya akan menambahkan correlation `request_id` berbasis MDC dan strategi retry/outbox untuk meningkatkan reliabilitas audit MongoDB.

## 5. Asumsi dan keputusan di luar kontrak

- `items` pada update diperlakukan sebagai penggantian penuh, bukan patch parsial.
- `has_key=null` diperlakukan sebagai `false`; `items=null` diperlakukan sebagai daftar kosong.
- Hanya status `DRAFT` dan `SUBMITTED` yang diterima untuk item sync baru, sedangkan update sync dikunci jika status server `SUBMITTED` atau `APPROVED`.
- Pemeriksaan payload identik dilakukan sebelum pemeriksaan version/status sehingga retry identik tetap menghasilkan `DUPLICATE`.
- Actor transisi yang kosong menggunakan nilai `system`; device sync yang kosong menggunakan `sync-client`.
- Properti response bernilai `null` dapat dihilangkan oleh Jackson karena DTO menggunakan `JsonInclude.NON_NULL`.
- Backend container menggunakan hostname service Compose (`postgres` dan `mongodb`), sedangkan backend yang berjalan langsung di host menggunakan `localhost`.
- `pom.xml` saat ini menggunakan Quarkus `4.0.2`; implementasi tetap menggunakan Java 21 dan API Quarkus yang sesuai kebutuhan technical test.

## 6. Belum dikerjakan atau diketahui bermasalah

- Benchmark sebelum/sesudah pada 50.000 inspeksi belum dilakukan, sehingga index performa PostgreSQL tambahan belum ditentukan.
- Correlation `request_id` khusus per request belum diimplementasikan; JSON console logging sudah tersedia.
- Konsistensi audit PostgreSQL–MongoDB belum menggunakan transactional outbox. Kegagalan MongoDB setelah transaksi PostgreSQL berhasil masih memerlukan strategi retry/reconciliation produksi.
- Docker Compose dan multi-stage image sudah disiapkan, tetapi kompatibilitas dapat berbeda antara Docker Compose dan provider eksternal Podman Compose.
- Frontend belum memiliki automated browser/E2E test; pengujian otomatis saat ini berfokus pada kontrak backend.

## 7. Deklarasi AI

- **Tools yang dipakai:** OpenCode coding agent, Context7 untuk memeriksa dokumentasi library, serta lint/build/test lokal sebagai verifikasi.
- **Bagian yang dibantu AI:** penyusunan frontend, Sync feature, diagnosis konfigurasi Docker/Compose, penyusunan README, dan pembuatan suite integration test backend.
- **Bagian yang ditulis dan diputuskan oleh kandidat:** kontrak domain, penyesuaian kebutuhan technical test, inspection, vehicle, verifikasi hasil, konfigurasi environment lokal, serta keputusan akhir atas perubahan source code.
- **Contoh saat hasil AI salah atau berlebihan:** konfigurasi awal menganggap file Compose berada di root dan menyarankan path `./backend/.env`; setelah file dipindahkan ke `backend/`, path tersebut menjadi `backend/backend/.env`. Kesalahan diketahui dari pemeriksaan struktur repository dan diperbaiki menjadi `./.env`, build context `.`, serta Dockerfile aktual `DockerFile.yaml`.
