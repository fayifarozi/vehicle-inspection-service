import { useEffect, useMemo, useState } from 'react'
import { AlertCircle, CarFront, CheckCircle2, ClipboardCheck, Loader2, Save, Send } from 'lucide-react'
import { useNavigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import checklistJson from '@/data/checklist.json'
import { ApiError, inspectionApi } from '@/lib/api'
import type {
  ApiFieldError,
  ChecklistData,
  FieldErrors,
  Inspection,
  InspectionCondition,
  InspectionDraft,
  InspectionItem,
  InspectionStatus,
  Vehicle,
} from '@/types/inspection'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import {
  Combobox,
  ComboboxContent,
  ComboboxEmpty,
  ComboboxInput,
  ComboboxItem,
  ComboboxList,
} from '@/components/ui/combobox'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Switch } from '@/components/ui/switch'
import { Textarea } from '@/components/ui/textarea'

const checklist = checklistJson as ChecklistData
const points = checklist.vehicle_types.CAR

function emptyItems(): InspectionItem[] {
  return points.map((point) => ({
    point_code: point.point_code,
    condition: '',
    note: '',
    photo_refs: [],
  }))
}

const initialDraft: InspectionDraft = {
  vehicle_id: null,
  inspector_name: '',
  has_key: true,
  items: emptyItems(),
}

function mergeItems(items: InspectionItem[]): InspectionItem[] {
  const existing = new Map(items.map((item) => [item.point_code, item]))
  return points.map((point) => {
    const item = existing.get(point.point_code)
    return item
      ? { ...item, note: item.note || '', photo_refs: item.photo_refs || [] }
      : { point_code: point.point_code, condition: '', note: '', photo_refs: [] }
  })
}

function validateDraft(draft: InspectionDraft, forSubmit: boolean): FieldErrors {
  const errors: FieldErrors = {}

  if (!draft.vehicle_id) errors.vehicle_id = 'Kendaraan wajib dipilih.'
  if (!draft.inspector_name.trim()) errors.inspector_name = 'Nama inspector wajib diisi.'

  draft.items.forEach((item) => {
    const prefix = `items.${item.point_code}`
    if (forSubmit && !item.condition) {
      errors[`${prefix}.condition`] = 'Kondisi wajib dipilih sebelum submit.'
      return
    }
    if (!item.condition) return
    if (item.condition === 'NOT_INSPECTABLE' && !item.note.trim()) {
      errors[`${prefix}.note`] = 'Catatan wajib untuk kondisi tidak dapat diperiksa.'
    }
    if (item.condition === 'MAJOR_DAMAGE' && item.photo_refs.length === 0) {
      errors[`${prefix}.photo_refs`] = 'Minimal satu referensi foto wajib diisi.'
    }
  })

  return errors
}

function mapApiErrors(errors: ApiFieldError[], currentItems: InspectionItem[]): FieldErrors {
  const mapped: FieldErrors = {}
  for (const error of errors) {
    let field = error.field
    const indexed = field.match(/^items\[(\d+)]\.(.+)$/)
    if (indexed) {
      const pointCode = currentItems[Number(indexed[1])]?.point_code
      if (pointCode) field = `items.${pointCode}.${indexed[2]}`
    } else if (/^items\.[^.]+$/.test(field)) {
      field = `${field}.condition`
    }
    mapped[field] = error.reason
  }
  return mapped
}

function statusBadgeClass(status: InspectionStatus) {
  if (status === 'APPROVED') return 'border-emerald-200 bg-emerald-50 text-emerald-700'
  if (status === 'RECHECK') return 'border-amber-200 bg-amber-50 text-amber-700'
  if (status === 'SUBMITTED') return 'border-blue-200 bg-blue-50 text-blue-700'
  return 'border-slate-200 bg-slate-900 text-white'
}

export function InspectionFormPage() {
  const { id: idParam } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const inspectionId = idParam ? Number(idParam) : undefined
  const invalidId = idParam !== undefined && (!Number.isInteger(inspectionId) || Number(inspectionId) <= 0)
  const [vehicles, setVehicles] = useState<Vehicle[]>([])
  const [vehiclesLoading, setVehiclesLoading] = useState(true)
  const [vehiclesError, setVehiclesError] = useState<string | null>(null)
  const [inspection, setInspection] = useState<Inspection | null>(null)
  const [loading, setLoading] = useState(Boolean(inspectionId) && !invalidId)
  const [saving, setSaving] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [draft, setDraft] = useState<InspectionDraft>(initialDraft)
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})

  useEffect(() => {
    const controller = new AbortController()

    inspectionApi
      .listVehicles(controller.signal)
      .then(setVehicles)
      .catch((cause: unknown) => {
        if (cause instanceof DOMException && cause.name === 'AbortError') return
        setVehiclesError(cause instanceof Error ? cause.message : 'Gagal memuat kendaraan')
      })
      .finally(() => {
        if (!controller.signal.aborted) setVehiclesLoading(false)
      })

    return () => controller.abort()
  }, [])

  useEffect(() => {
    if (!inspectionId || invalidId) return

    const controller = new AbortController()

    inspectionApi
      .getInspection(inspectionId, controller.signal)
      .then((loadedInspection) => {
        setInspection(loadedInspection)
        setDraft({
          vehicle_id: loadedInspection.vehicle_id,
          inspector_name: loadedInspection.inspector_name,
          has_key: loadedInspection.has_key,
          items: mergeItems(loadedInspection.items),
        })
      })
      .catch((cause: unknown) => {
        if (cause instanceof DOMException && cause.name === 'AbortError') return
        setError(cause instanceof Error ? cause.message : 'Gagal memuat inspeksi')
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })

    return () => controller.abort()
  }, [inspectionId, invalidId])

  const status = inspection?.status || 'DRAFT'
  const canEdit = !inspection || status === 'DRAFT' || status === 'RECHECK'
  const busy = saving || submitting
  const groupedPoints = useMemo(
    () => checklist.sections.map((section) => ({
      section,
      points: points.filter((point) => point.section === section)
    })),
    [],
  )

  function setHasKey(hasKey: boolean) {
    setDraft((current) => ({
      ...current,
      has_key: hasKey,
      items: current.items.map((item) => {
        const isEngine = points.find((point) => point.point_code === item.point_code)?.section === 'ENGINE'
        if (!hasKey && isEngine) {
          return { ...item, condition: 'NOT_INSPECTABLE', note: item.note || 'Kunci kendaraan tidak tersedia' }
        }
        return item
      }),
    }))
    setFieldErrors((current) => ({ ...current, has_key: '' }))
  }

  function updateItem(pointCode: string, patch: Partial<InspectionItem>) {
    setDraft((current) => ({
      ...current,
      items: current.items.map((item) => (item.point_code === pointCode ? { ...item, ...patch } : item)),
    }))
    setFieldErrors((current) => {
      const next = { ...current }
      Object.keys(patch).forEach((key) => delete next[`items.${pointCode}.${key}`])
      return next
    })
  }

  function createPayload(): InspectionDraft {
    return {
      ...draft,
      inspector_name: draft.inspector_name.trim(),
      items: draft.items
        .filter((item) => item.condition !== '')
        .map((item) => ({ ...item, note: item.note.trim(), photo_refs: item.photo_refs.filter(Boolean) })),
    }
  }

  function handleFailure(cause: unknown) {
    const message = cause instanceof Error ? cause.message : 'Terjadi kesalahan.'
    if (cause instanceof ApiError) setFieldErrors(mapApiErrors(cause.errors, draft.items))
    toast.error(message)
  }

  async function handleSave() {
    const errors = validateDraft(draft, false)
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) {
      toast.error('Periksa kembali field yang belum valid.')
      return
    }

    setSaving(true)
    try {
      const payload = createPayload()
      const saved = inspection
        ? await inspectionApi.updateInspection(inspection.id, inspection.version, payload)
        : await inspectionApi.createInspection(payload)
      setInspection(saved)
      toast.success('Draft inspeksi berhasil disimpan.')
      if (!inspectionId) navigate(`/inspections/${saved.id}`, { replace: true })
    } catch (cause) {
      handleFailure(cause)
    } finally {
      setSaving(false)
    }
  }

  async function handleSubmit() {
    const errors = validateDraft(draft, true)
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) {
      toast.error('Lengkapi seluruh checklist sebelum submit.')
      return
    }

    setSubmitting(true)
    try {
      const payload = createPayload()
      const saved = inspection
        ? await inspectionApi.updateInspection(inspection.id, inspection.version, payload)
        : await inspectionApi.createInspection(payload)
      setInspection(saved)

      const submittedInspection = await inspectionApi.submitInspection(saved.id, payload.inspector_name)
      setInspection(submittedInspection)
      toast.success('Inspeksi berhasil disubmit.')
      if (!inspectionId) navigate(`/inspections/${submittedInspection.id}`, { replace: true })
    } catch (cause) {
      handleFailure(cause)
    } finally {
      setSubmitting(false)
    }
  }

  if (invalidId) {
    return <StateMessage title="ID inspeksi tidak valid" description="Gunakan ID inspeksi berupa angka positif." />
  }

  if (loading) {
    return <StateMessage loading title="Memuat inspeksi" description="Mengambil data terbaru dari server..." />
  }

  if (error) {
    return <StateMessage title="Inspeksi tidak dapat dimuat" description={error} />
  }

  return (
    <main className="min-h-screen bg-slate-50 text-slate-950">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-5 py-4 md:px-8">
          <div className="flex items-center gap-3">
            <div className="flex size-10 items-center justify-center rounded-xl bg-slate-900 text-white">
              <ClipboardCheck className="size-5" />
            </div>
            <div>
              <p className="font-semibold">Vehicle Inspection</p>
              <p className="text-xs text-slate-500">Form pemeriksaan kendaraan</p>
            </div>
          </div>

        </div>
      </header>

      <div className="mx-auto max-w-7xl px-5 py-7 md:px-8 md:py-9">

        <div className="mx-auto flex justify-between mb-7">
          <div>
            <h1 className="text-2xl font-bold tracking-tight md:text-3xl">
              {inspection ? `Inspeksi #${inspection.id}` : 'Inspeksi Baru'}
            </h1>
            <p className="mt-1 text-sm text-slate-500">
              Lengkapi informasi kendaraan dan kondisi pada setiap titik pemeriksaan.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <Badge variant="outline" className={statusBadgeClass(status)}>{status}</Badge>
            <Badge variant="secondary">v{inspection?.version || 1}</Badge>
          </div>
        </div>

        {(vehiclesError || !canEdit) && (
          <div className="mb-5 flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
            <AlertCircle className="mt-0.5 size-4 shrink-0" />
            <p>{vehiclesError || `Inspeksi berstatus ${status} dan tidak dapat diubah.`}</p>
          </div>
        )}

        <Card className="mb-6 bg-[#FFFAFB]">
          <CardHeader>
            <CardTitle>Informasi inspeksi</CardTitle>
            <CardDescription>Data dasar kendaraan dan petugas pemeriksa.</CardDescription>
          </CardHeader>
          <CardContent className="grid gap-5 md:grid-cols-2 lg:grid-cols-3">
            <Field label="Kendaraan" error={fieldErrors.vehicle_id} className="lg:col-span-1">
              <Combobox
                items={vehicles}
                value={vehicles.find((vehicle) => vehicle.id === draft.vehicle_id) ?? null}
                onValueChange={(vehicle) => {
                  setDraft((current) => ({
                    ...current,
                    vehicle_id: vehicle?.id ?? null
                  }))
                  setFieldErrors((current) => ({
                    ...current,
                    vehicle_id: ''
                  }))
                }}
                itemToStringLabel={(vehicle) =>
                  `${vehicle.plate_number} - ${vehicle.brand} ${vehicle.model} (${vehicle.year})`
                }
                itemToStringValue={(vehicle) => vehicle.id.toString()}
                isItemEqualToValue={(vehicle, selectedVehicle) => vehicle.id === selectedVehicle.id}
                disabled={!canEdit || vehiclesLoading || Boolean(inspection)}
              >
                <ComboboxInput
                  placeholder={vehiclesLoading ? 'Memuat kendaraan...' : 'Cari plat nomor atau brand'}
                  aria-label="Pilih kendaraan"
                  aria-invalid={Boolean(fieldErrors.vehicle_id)}
                  showClear={!inspection}
                />
                <ComboboxContent>
                  <ComboboxEmpty>Kendaraan tidak ditemukan.</ComboboxEmpty>
                  <ComboboxList>
                    {(vehicle) => (
                      <ComboboxItem key={vehicle.id} value={vehicle}>
                        <div className="flex flex-col">
                          <span className="font-medium">{vehicle.plate_number}</span>
                          <span className="text-xs text-slate-500">
                            {vehicle.brand} {vehicle.model} {vehicle.year}
                          </span>
                        </div>
                      </ComboboxItem>
                    )}
                  </ComboboxList>
                </ComboboxContent>
              </Combobox>
            </Field>

            <Field label="Nama inspector" error={fieldErrors.inspector_name} className="lg:col-span-1">
              <Input
                value={draft.inspector_name}
                onChange={(event) => {
                  setDraft((current) => ({
                    ...current,
                    inspector_name: event.target.value
                  }
                  ))
                  setFieldErrors((current) => ({
                    ...current,
                    inspector_name: ''
                  }))
                }}
                placeholder="Masukkan nama inspector"
                aria-invalid={Boolean(fieldErrors.inspector_name)}
                disabled={!canEdit}
              />
            </Field>

            <Field label="Ketersediaan kunci" error={fieldErrors.has_key} className="lg:col-span-1">
              <div className="flex h-10 items-center justify-between rounded-lg border border-slate-200 bg-slate-50 px-3">
                <span className="text-sm text-slate-700">{draft.has_key ? 'Kunci tersedia' : 'Tidak ada kunci'}</span>
                <Switch checked={draft.has_key} onCheckedChange={setHasKey} disabled={!canEdit} aria-label="Kunci tersedia" />
              </div>
            </Field>
          </CardContent>
        </Card>

        <div className="space-y-6">
          {groupedPoints.map(({ section, points: sectionPoints }) => (
            <Card key={section} className="bg-[#FFFAFB]">
              <CardHeader className="border-b border-slate-100">
                <div className="flex items-center gap-3">
                  <div className="flex size-9 items-center justify-center rounded-lg bg-slate-100 text-slate-700">
                    <CarFront className="size-4" />
                  </div>
                  <div>
                    <CardTitle>{section}</CardTitle>
                    <CardDescription>{sectionPoints.length} titik pemeriksaan</CardDescription>
                  </div>
                </div>
              </CardHeader>
              <CardContent className="divide-y divide-slate-100 p-0">
                {sectionPoints.map((point, index) => {
                  const item = draft.items.find((entry) => entry.point_code === point.point_code)!
                  const lockedEngine = !draft.has_key && section === 'ENGINE'
                  const prefix = `items.${point.point_code}`
                  return (
                    <div key={point.point_code} className="grid gap-4 p-5 md:grid-cols-12 md:items-start">
                      <div className="md:col-span-3">
                        <div className="flex items-start gap-3">
                          <span className="flex size-7 shrink-0 items-center justify-center rounded-full bg-slate-100 text-xs font-semibold text-slate-600">
                            {index + 1}
                          </span>
                          <div>
                            <p className="text-sm font-semibold text-slate-900">{point.label}</p>
                            <p className="mt-0.5 text-xs text-slate-400">{point.point_code}</p>
                          </div>
                        </div>
                      </div>

                      <Field label="Kondisi" error={fieldErrors[`${prefix}.condition`]} className="md:col-span-3">
                        <Select
                          value={item.condition}
                          onValueChange={(value) => updateItem(point.point_code, { condition: value as InspectionCondition })}
                          disabled={!canEdit || lockedEngine}
                        >
                          <SelectTrigger aria-invalid={Boolean(fieldErrors[`${prefix}.condition`])}>
                            <SelectValue placeholder="Pilih kondisi" />
                          </SelectTrigger>
                          <SelectContent>
                            {checklist.conditions.map((condition) => (
                              <SelectItem key={condition} value={condition}>{condition.replaceAll('_', ' ')}</SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      </Field>

                      <Field label="Catatan" error={fieldErrors[`${prefix}.note`]} className="md:col-span-3">
                        <Textarea
                          value={item.note}
                          onChange={(event) => updateItem(point.point_code, { note: event.target.value })}
                          placeholder={item.condition === 'NOT_INSPECTABLE' ? 'Wajib diisi' : 'Opsional'}
                          aria-invalid={Boolean(fieldErrors[`${prefix}.note`])}
                          disabled={!canEdit}
                          className="min-h-10"
                        />
                      </Field>

                      <Field label="Referensi foto" error={fieldErrors[`${prefix}.photo_refs`]} className="md:col-span-3">
                        <Input
                          value={item.photo_refs.join(', ')}
                          onChange={(event) =>
                            updateItem(point.point_code, {
                              photo_refs: event.target.value.split(',').map((value) => value.trim()).filter(Boolean),
                            })
                          }
                          placeholder={item.condition === 'MAJOR_DAMAGE' ? 'foto-depan.jpg' : 'Pisahkan dengan koma'}
                          disabled={!canEdit}
                        />
                      </Field>
                    </div>
                  )
                })}
              </CardContent>
            </Card>
          ))}
        </div>

        <div className="sticky bottom-0 z-10 mt-7 border-t border-slate-200 bg-slate-50/95 py-4 backdrop-blur">
          <div className="flex flex-col-reverse justify-end gap-3 sm:flex-row">
            <Button variant="outline" size="lg" onClick={handleSave} disabled={!canEdit || busy}>
              {saving ? <Loader2 className="size-4 animate-spin" /> : <Save className="size-4" />}
              Simpan Draft
            </Button>
            <Button size="lg" onClick={handleSubmit} disabled={!canEdit || busy}>
              {submitting ? <Loader2 className="size-4 animate-spin" /> : <Send className="size-4" />}
              Submit
            </Button>
          </div>
        </div>
      </div>
    </main>
  )
}

function Field({ label, error, className, children }: {
  label: string;
  error?: string; className?:
  string; children: React.ReactNode
}) {
  return (
    <div className={className}>
      <Label className="mb-1.5 block">{label}</Label>
      {children}
      {error && <p className="mt-1.5 text-xs font-medium text-red-600">{error}</p>}
    </div>
  )
}

function StateMessage({ title, description, loading = false }: {
  title: string;
  description: string;
  loading?: boolean
}) {
  return (
    <main className="flex min-h-screen items-center justify-center bg-slate-50 p-5">
      <Card className="w-full max-w-md text-center">
        <CardContent className="flex flex-col items-center p-8">
          {loading ? <Loader2 className="mb-4 size-8 animate-spin text-slate-600" />
            : <AlertCircle className="mb-4 size-8 text-red-500" />}

          <h1 className="text-lg font-semibold">{title}</h1>
          <p className="mt-2 text-sm text-slate-500">{description}</p>

          {!loading && <Button className="mt-5" onClick={() => window.location.reload()}>
            <CheckCircle2 className="size-4" />Coba lagi
          </Button>}
        </CardContent>
      </Card>
    </main>
  )
}
