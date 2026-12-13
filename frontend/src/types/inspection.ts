export type InspectionStatus = 'DRAFT' | 'SUBMITTED' | 'APPROVED' | 'RECHECK'

export type InspectionCondition =
  | 'GOOD'
  | 'MINOR_DAMAGE'
  | 'MAJOR_DAMAGE'
  | 'NOT_INSPECTABLE'

export type ChecklistSection = 'EXTERIOR' | 'INTERIOR' | 'ENGINE'

export interface Vehicle {
  id: number
  plate_number: string
  type: string
  brand: string
  model: string
  year: number
}

export interface InspectionItem {
  point_code: string
  condition: InspectionCondition | ''
  note: string
  photo_refs: string[]
}

export interface Inspection {
  id: number
  vehicle_id: number
  client_id: string | null
  inspector_name: string
  has_key: boolean
  status: InspectionStatus
  version: number
  created_at: string
  updated_at: string
  items: InspectionItem[]
}

export interface InspectionDraft {
  vehicle_id: number | null
  inspector_name: string
  has_key: boolean
  items: InspectionItem[]
}

export interface ApiFieldError {
  field: string
  reason: string
}

export interface ApiResponse<T> {
  success: boolean
  message: string
  data: T
  errors?: ApiFieldError[]
}

export interface ChecklistPoint {
  point_code: string
  section: ChecklistSection
  label: string
}

export interface ChecklistData {
  version: number
  note: string
  sections: ChecklistSection[]
  conditions: InspectionCondition[]
  vehicle_types: {
    CAR: ChecklistPoint[]
  }
}

export type FieldErrors = Record<string, string>
