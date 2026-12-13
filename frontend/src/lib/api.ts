import type {
  ApiFieldError,
  ApiResponse,
  Inspection,
  InspectionDraft,
  Vehicle,
} from '@/types/inspection'

const API_URL = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/$/, '')

export class ApiError extends Error {
  status: number
  errors: ApiFieldError[]

  constructor(message: string, status: number, errors: ApiFieldError[] = []) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.errors = errors
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<ApiResponse<T>> {
  let response: Response

  try {
    response = await fetch(`${API_URL}${path}`, {
      ...init,
      headers: {
        Accept: 'application/json',
        ...(init?.body ? { 'Content-Type': 'application/json' } : {}),
        ...init?.headers,
      },
    })
  } catch (cause) {
    if (cause instanceof DOMException && cause.name === 'AbortError') {
      throw cause
    }
    throw new ApiError('Tidak dapat terhubung ke server. Periksa koneksi dan API URL.', 0)
  }

  let payload: ApiResponse<T> | undefined
  try {
    payload = (await response.json()) as ApiResponse<T>
  } catch {
    // The fallback below handles empty or non-JSON responses.
  }

  if (!response.ok || !payload?.success) {
    throw new ApiError(
      payload?.message || `Permintaan gagal (${response.status})`,
      response.status,
      payload?.errors || [],
    )
  }

  return payload
}

export const inspectionApi = {
  async listVehicles(signal?: AbortSignal) {
    try {
      return (await request<Vehicle[]>('/api/v1/vehicles', { signal })).data
    } catch (cause) {
      // Compatibility with the current backend implementation, which exposes
      // the singular route while the technical-test contract uses /vehicles.
      if (cause instanceof ApiError && cause.status === 404) {
        return (await request<Vehicle[]>('/api/v1/vehicle', { signal })).data
      }
      throw cause
    }
  },

  async getInspection(id: number, signal?: AbortSignal) {
    return (await request<Inspection>(`/api/v1/inspections/${id}`, { signal })).data
  },

  async createInspection(draft: InspectionDraft) {
    return (
      await request<Inspection>('/api/v1/inspections', {
        method: 'POST',
        body: JSON.stringify(draft),
      })
    ).data
  },

  async updateInspection(id: number, version: number, draft: InspectionDraft) {
    return (
      await request<Inspection>(`/api/v1/inspections/${id}`, {
        method: 'PUT',
        body: JSON.stringify({
          version,
          inspector_name: draft.inspector_name,
          has_key: draft.has_key,
          items: draft.items,
        }),
      })
    ).data
  },

  async submitInspection(id: number, actor: string) {
    return (
      await request<Inspection>(`/api/v1/inspections/${id}/transition`, {
        method: 'POST',
        body: JSON.stringify({ to: 'SUBMITTED', actor, note: 'Submitted from inspection form' }),
      })
    ).data
  },
}
