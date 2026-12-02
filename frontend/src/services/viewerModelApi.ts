
import { getJson } from './httpClient'

import type {
  ViewerModelResponse,
  ResolvedViewerModelResponse,
  ViewerMeshResponse,
} from '../types/catalog'

/**
 * Retrieve all enabled viewer models.
 */
export function getViewerModels(
  signal?: AbortSignal,
): Promise<ViewerModelResponse[]> {
  return getJson<ViewerModelResponse[]>(
    '/viewer-models',
    signal,
  )
}

/**
 * Retrieve a viewer model by its public code.
 */
export function getViewerModel(
  code: string,
  signal?: AbortSignal,
): Promise<ViewerModelResponse> {
  return getJson<ViewerModelResponse>(
    `/viewer-models/${encodeURIComponent(code)}`,
    signal,
  )
}

/**
 * Retrieve all mesh-to-component mappings
 * associated with a viewer model.
 */
export function getViewerModelMeshes(
  code: string,
  signal?: AbortSignal,
): Promise<ViewerMeshResponse[]> {
  return getJson<ViewerMeshResponse[]>(
    `/viewer-models/${encodeURIComponent(code)}/meshes`,
    signal,
  )
}

/**
 * Resolve the viewer models available for
 * a specific vehicle variant.
 */
export function getVariantViewerModels(
  variantId: string,
  signal?: AbortSignal,
): Promise<ResolvedViewerModelResponse[]> {
  return getJson<ResolvedViewerModelResponse[]>(
    `/variants/${encodeURIComponent(variantId)}/viewer-models`,
    signal,
  )
}
