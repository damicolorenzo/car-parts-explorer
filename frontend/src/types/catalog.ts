
export interface AssemblyResponse {
  id: string
  code: string
  name: string
  description: string | null
}

export interface ComponentResponse {
  id: string
  assemblyId: string
  code: string
  name: string
  description: string | null
  functionDescription: string | null
  material: string | null
}

export interface ViewerMeshResponse {
  viewerModelId: string
  meshName: string
  component: ComponentResponse
}


export interface PartResponse {
  id: string
  brand: string
  partNumber: string
  oemReference: string | null
  name: string
  description: string | null
  createdAt: string
}

export interface ManufacturerResponse {
  id: string
  name: string
}

export interface VehicleModelResponse {
  id: string
  name: string
}

export interface VehicleGenerationResponse {
  id: string
  name: string
}

export interface VehicleVariantResponse {
  id: string
  name: string
  engineCode: string | null
  fuelType: string | null
  displacementCc: number | null
  powerKw: number | null
  transmission: string | null
  drivetrain: string | null
}


export type ViewerModelType =
  | 'GLTF'
  | 'PROCEDURAL'

export type ViewerModelCategory =
  | 'EXTERIOR'
  | 'INTERIOR'
  | 'ENGINE'
  | 'TRANSMISSION'
  | 'BRAKES'
  | 'SUSPENSION'
  | 'STEERING'
  | 'ELECTRICAL'
  | 'OTHER'

export type ViewerModelAccuracy =
  | 'GENERIC'
  | 'REPRESENTATIVE'
  | 'VERIFIED'

export type ViewerModelAssociationLevel =
  | 'VARIANT'
  | 'GENERATION'
  | 'GLOBAL_FALLBACK'

export interface ViewerModelResponse {
  id: string
  code: string
  name: string
  description: string | null
  modelType: ViewerModelType
  category: ViewerModelCategory
  assetPath: string | null
  proceduralKey: string | null
  accuracyLevel: ViewerModelAccuracy
  sourceUrl: string | null
  license: string | null
}

export interface ResolvedViewerModelResponse {
  associationLevel: ViewerModelAssociationLevel
  model: ViewerModelResponse
}

export interface AvailableViewerModel {
  model: ViewerModelResponse
  associationLevel: ViewerModelAssociationLevel | null
}