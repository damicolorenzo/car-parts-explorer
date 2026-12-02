
import {
  computed,
  onScopeDispose,
  readonly,
  ref,
  watch,
} from 'vue'

import type { Ref } from 'vue'

import type {
  AvailableViewerModel,
} from '../types/catalog'

import {
  getViewerModels,
  getVariantViewerModels,
} from '../services/viewerModelApi'

import { ApiError } from '../services/httpClient'

export function useViewerModels(
  variantId: Readonly<Ref<string | null>>,
) {
  const models = ref<AvailableViewerModel[]>([])

  const selectedModelCode = ref<string | null>(null)

  const loading = ref(false)
  const error = ref<string | null>(null)

  let abortController: AbortController | null = null
  let requestId = 0

  // ==================================================
  // Computed state
  // ==================================================

  const selectedModel = computed(() => {
    return models.value.find(
      entry => entry.model.code === selectedModelCode.value,
    ) ?? null
  })

  const hasModels = computed(() => {
    return models.value.length > 0
  })

  const hasSelectedModel = computed(() => {
    return selectedModel.value !== null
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
  // Selection management
  // ==================================================

  function selectModel(code: string | null): void {
    if (code === null) {
      selectedModelCode.value = null
      return
    }

    const exists = models.value.some(
      entry => entry.model.code === code,
    )

    if (!exists) return

    selectedModelCode.value = code
  }

  function synchronizeSelection(
    preferredCode: string | null,
  ): void {
    if (models.value.length === 0) {
      selectedModelCode.value = null
      return
    }

    const preferredModel = models.value.find(
      entry => entry.model.code === preferredCode,
    )

    if (preferredModel) {
      selectedModelCode.value = preferredModel.model.code
      return
    }

    // Prefer an exterior model when available.
    const exteriorModel = models.value.find(
      entry => entry.model.category === 'EXTERIOR',
    )

    selectedModelCode.value =
      exteriorModel?.model.code
      ?? models.value[0]?.model.code
      ?? null
  }

  // ==================================================
  // Catalog loading
  // ==================================================

  async function loadModels(): Promise<void> {
    const preferredCode = selectedModelCode.value

    cancelRequest()

    const currentRequestId = requestId
    const controller = new AbortController()

    abortController = controller

    const currentVariantId = variantId.value

    loading.value = true
    error.value = null

    // Remove models belonging to the previous catalog.
    models.value = []

    try {
      let availableModels: AvailableViewerModel[]

      if (currentVariantId !== null) {
        const response = await getVariantViewerModels(
          currentVariantId,
          controller.signal,
        )

        availableModels = response.map(entry => ({
          model: entry.model,
          associationLevel: entry.associationLevel,
        }))
      } else {
        const response = await getViewerModels(
          controller.signal,
        )

        availableModels = response.map(model => ({
          model,
          associationLevel: null,
        }))
      }

      if (
        currentRequestId !== requestId
        || controller.signal.aborted
      ) {
        return
      }

      models.value = availableModels

      synchronizeSelection(preferredCode)
    } catch (cause: unknown) {
      if (
        currentRequestId !== requestId
        || controller.signal.aborted
      ) {
        return
      }

      models.value = []
      selectedModelCode.value = null

      if (cause instanceof ApiError) {
        if (cause.status === 404) {
          error.value =
            'The selected vehicle or viewer catalog was not found.'
        } else {
          error.value =
            `Unable to load viewer models (HTTP ${cause.status}).`
        }
      } else {
        error.value =
          'Unable to load viewer models. Please try again.'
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

  function clearModels(): void {
    cancelRequest()

    models.value = []
    selectedModelCode.value = null
    error.value = null
  }

  function refresh(): Promise<void> {
    return loadModels()
  }

  // ==================================================
  // Reactive lifecycle
  // ==================================================

  watch(
    variantId,
    () => {
      void loadModels()
    },
    {
      immediate: true,
      flush: 'sync',
    },
  )

  onScopeDispose(clearModels)

  return {
    models: readonly(models),
    selectedModelCode: readonly(selectedModelCode),
    selectedModel,
    hasModels,
    hasSelectedModel,
    loading: readonly(loading),
    error: readonly(error),

    selectModel,
    refresh,
    clearModels,
  }
}
