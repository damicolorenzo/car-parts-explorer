
import {
  computed,
  onScopeDispose,
  readonly,
  shallowRef,
  ref,
  watch,
} from 'vue'

import type { Ref } from 'vue'

import type {
  AvailableViewerModel,
} from '../types/catalog'

import type {
  ViewerModelConfig,
} from '../types/viewer'

import {
  getViewerModelMeshes,
} from '../services/viewerModelApi'

import {
  toViewerModelConfig,
} from '../adapters/viewerModelAdapter'

import {
  hasProceduralModel,
} from '../models/procedural/registry'

import { ApiError } from '../services/httpClient'

export function useViewerModelConfig(
  selectedModel: Readonly<
    Ref<Readonly<AvailableViewerModel> | null>
  >,
) {
  const config =
    shallowRef<ViewerModelConfig | null>(null)

  const loading = ref(false)
  const error = ref<string | null>(null)

  let abortController: AbortController | null = null
  let requestId = 0

  const hasConfig = computed(() => {
    return config.value !== null
  })

  // ==================================================
  // Request management
  // ==================================================

  function cancelRequest(): void {
    requestId += 1

    abortController?.abort()
    abortController = null

    loading.value = false
  }

  // ==================================================
  // Configuration validation
  // ==================================================

  function validateConfiguration(
    candidate: ViewerModelConfig,
  ): void {
    if (candidate.modelType === 'procedural') {
      const key =
        candidate.proceduralKey ?? candidate.id

      if (!hasProceduralModel(key)) {
        throw new Error(
          `Unsupported procedural model: "${key}".`,
        )
      }
    }

    if (candidate.modelType === 'gltf') {
      if (!candidate.modelPath?.trim()) {
        throw new Error(
          `Missing asset path for "${candidate.id}".`,
        )
      }
    }
  }

  // ==================================================
  // Configuration loading
  // ==================================================

  async function loadConfig(): Promise<void> {
    cancelRequest()

    config.value = null
    error.value = null

    const selection = selectedModel.value

    if (selection === null) {
      return
    }

    const model = selection.model

    const currentRequestId = requestId
    const controller = new AbortController()

    abortController = controller
    loading.value = true

    try {
      const mappings = await getViewerModelMeshes(
        model.code,
        controller.signal,
      )

      if (
        currentRequestId !== requestId
        || controller.signal.aborted
      ) {
        return
      }

      const candidate = toViewerModelConfig(
        model,
        mappings,
      )

      validateConfiguration(candidate)

      config.value = candidate
    } catch (cause: unknown) {
      if (
        currentRequestId !== requestId
        || controller.signal.aborted
      ) {
        return
      }

      config.value = null

      if (cause instanceof ApiError) {
        if (cause.status === 404) {
          error.value =
            'The selected viewer model is no longer available.'
        } else {
          error.value =
            `Unable to load model configuration `
            + `(HTTP ${cause.status}).`
        }
      } else if (cause instanceof Error) {
        error.value = cause.message
      } else {
        error.value =
          'Unable to load the selected model.'
      }
    } finally {
      if (currentRequestId === requestId) {
        loading.value = false
        abortController = null
      }
    }
  }

  // ==================================================
  // Public actions
  // ==================================================

  function clearConfig(): void {
    cancelRequest()

    config.value = null
    error.value = null
  }

  function refresh(): Promise<void> {
    return loadConfig()
  }

  // ==================================================
  // Reactive lifecycle
  // ==================================================

  watch(
    selectedModel,
    () => {
      void loadConfig()
    },
    {
      immediate: true,
      flush: 'sync',
    },
  )

  onScopeDispose(clearConfig)

  return {
    config: computed(() => config.value),
    hasConfig,
    loading: readonly(loading),
    error: readonly(error),

    refresh,
    clearConfig,
  }
}
