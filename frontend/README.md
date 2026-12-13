# Vehicle Inspection Frontend

Frontend technical test untuk form inspeksi kendaraan, dibangun dengan Vite, React, TypeScript, React Router, Tailwind CSS, dan komponen shadcn/ui.

## Menjalankan aplikasi

```bash
npm install
cp .env.example .env
npm run dev
```

Aplikasi tersedia melalui route:

- `/inspections/new` — membuat inspeksi baru
- `/inspections/:id` — melihat dan mengubah inspeksi yang sudah ada
- route lainnya diarahkan ke `/inspections/new`

## Konfigurasi API

Default API URL adalah `http://localhost:8080`. Untuk menggantinya, isi `.env`:

```env
VITE_API_URL=http://localhost:8080
```

Backend harus mengizinkan origin Vite (biasanya `http://localhost:5173`) melalui konfigurasi CORS.

## Pemeriksaan kualitas

```bash
npm run lint
npm run build
```
