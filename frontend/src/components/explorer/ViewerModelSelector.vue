
<script setup lang="ts">
import { computed } from 'vue'

import type {
  AvailableViewerModel,
  ViewerModelCategory,
  ViewerModelType,
  ViewerModelAccuracy,
  ViewerModelAssociationLevel,
} from '../../types/catalog'

// ==================================================
// Props and events
// ==================================================

const props = defineProps<{
  models: readonly Readonly<AvailableViewerModel>[]
  selectedModelCode: string | null
  loading: boolean
  error: string | null
}>()

const emit = defineEmits<{
  select: [code: string | null]
  retry: []
}>()

// ==================================================
// Display labels
// ==================================================

const categoryLabels: Record<ViewerModelCategory, string> = {
  EXTERIOR: 'Exterior',
  INTERIOR: 'Interior',
  ENGINE: 'Engine',
  TRANSMISSION: 'Transmission',
  BRAKES: 'Brakes',
  SUSPENSION: 'Suspension',
  STEERING: 'Steering',
  ELECTRICAL: 'Electrical',
  OTHER: 'Other',
}

const modelTypeLabels: Record<ViewerModelType, string> = {
  GLTF: 'GLTF',
  PROCEDURAL: 'Procedural',
}

const accuracyLabels: Record<ViewerModelAccuracy, string> = {
  GENERIC: 'Generic',
  REPRESENTATIVE: 'Representative',
  VERIFIED: 'Verified',
}

const associationLabels: Record<
  ViewerModelAssociationLevel,
  string
> = {
  VARIANT: 'Vehicle variant',
  GENERATION: 'Vehicle generation',
  GLOBAL_FALLBACK: 'Generic fallback',
}

// ==================================================
// Computed state
// ==================================================

const selectedModel = computed(() => {
  return props.models.find(
    entry => entry.model.code === props.selectedModelCode,
  ) ?? null
})

const modelCountLabel = computed(() => {
  const count = props.models.length

  return `${count} available ${count === 1 ? 'model' : 'models'}`
})

const associationLabel = computed(() => {
  const associationLevel =
    selectedModel.value?.associationLevel

  if (!associationLevel) {
    return 'General catalog'
  }

  return associationLabels[associationLevel]
})

const accuracyNotice = computed(() => {
  const accuracy =
    selectedModel.value?.model.accuracyLevel

  switch (accuracy) {
    case 'GENERIC':
      return (
        'Educational model. Geometry is not '
        + 'verified for the selected vehicle.'
      )

    case 'REPRESENTATIVE':
      return (
        'Representative geometry. Exact dimensions '
        + 'and fitment are not verified.'
      )

    case 'VERIFIED':
      return (
        'Geometry classified as verified in the catalog. '
        + 'Replacement part compatibility must still '
        + 'be checked separately.'
      )

    default:
      return null
  }
})

// ==================================================
// Event handlers
// ==================================================

function onModelChange(event: Event): void {
  const target = event.target as HTMLSelectElement

  emit(
    'select',
    target.value || null,
  )
}
</script>

<template>
  <section
    class="viewer-model-selector"
    :aria-busy="loading"
  >
    <header class="selector-header">
      <h2>3D Model</h2>

      <span
        v-if="!loading && !error"
        class="model-count"
      >
        {{ modelCountLabel }}
      </span>
    </header>

    <!-- Loading state -->
    <div
      v-if="loading"
      class="selector-state"
      role="status"
    >
      Loading available viewer models...
    </div>

    <!-- Error state -->
    <div
      v-else-if="error"
      class="selector-state error-state"
      role="alert"
    >
      <p>{{ error }}</p>

      <button
        type="button"
        class="retry-button"
        @click="emit('retry')"
      >
        Retry
      </button>
    </div>

    <!-- Empty state -->
    <div
      v-else-if="models.length === 0"
      class="selector-state"
      role="status"
    >
      No viewer models are available for the
      current selection.
    </div>

    <!-- Model selector -->
    <template v-else>
      <label
        for="viewer-model-select"
        class="selector-label"
      >
        Available models
      </label>

      <select
        id="viewer-model-select"
        class="model-select"
        :value="selectedModelCode ?? ''"
        @change="onModelChange"
      >
        <option
          value=""
          disabled
        >
          Select a 3D model
        </option>

        <option
          v-for="entry in models"
          :key="entry.model.code"
          :value="entry.model.code"
        >
          {{ entry.model.name }}
        </option>
      </select>

      <!-- Selected model metadata -->
      <div
        v-if="selectedModel"
        class="model-details"
      >
        <h3>{{ selectedModel.model.name }}</h3>

        <dl class="metadata-grid">
          <div class="metadata-item">
            <dt>Category</dt>
            <dd>
              {{
                categoryLabels[
                  selectedModel.model.category
                ]
              }}
            </dd>
          </div>

          <div class="metadata-item">
            <dt>Model type</dt>
            <dd>
              {{
                modelTypeLabels[
                  selectedModel.model.modelType
                ]
              }}
            </dd>
          </div>

          <div class="metadata-item">
            <dt>Accuracy</dt>
            <dd>
              {{
                accuracyLabels[
                  selectedModel.model.accuracyLevel
                ]
              }}
            </dd>
          </div>

          <div class="metadata-item">
            <dt>Vehicle association</dt>
            <dd>{{ associationLabel }}</dd>
          </div>
        </dl>

        <p
          v-if="selectedModel.model.description"
          class="model-description"
        >
          {{ selectedModel.model.description }}
        </p>

        <p
          v-if="accuracyNotice"
          class="accuracy-notice"
        >
          {{ accuracyNotice }}
        </p>

        <div
          v-if="selectedModel.model.license"
          class="license-info"
        >
          License: {{ selectedModel.model.license }}
        </div>
      </div>
    </template>
  </section>
</template>

<style scoped>
.viewer-model-selector {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  border: 1px solid rgba(128, 128, 128, 0.3);
  border-radius: 10px;
}

.selector-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.selector-header h2 {
  margin: 0;
  font-size: 1.1rem;
}

.model-count {
  font-size: 0.8rem;
  opacity: 0.7;
}

.selector-label {
  font-size: 0.85rem;
  font-weight: 500;
}

.model-select {
  width: 100%;
  box-sizing: border-box;
  padding: 10px 12px;
  border: 1px solid rgba(128, 128, 128, 0.4);
  border-radius: 6px;
  background: transparent;
  color: inherit;
  font: inherit;
  color-scheme: light dark;
}

.model-details {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-top: 12px;
  border-top: 1px solid rgba(128, 128, 128, 0.2);
}

.model-details h3 {
  margin: 0;
  font-size: 1rem;
}

.metadata-grid {
  display: grid;
  grid-template-columns: repeat(
    auto-fit,
    minmax(140px, 1fr)
  );
  gap: 12px;
  margin: 0;
}

.metadata-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.metadata-item dt {
  font-size: 0.75rem;
  opacity: 0.7;
}

.metadata-item dd {
  margin: 0;
  font-size: 0.85rem;
  font-weight: 500;
}

.model-description {
  margin: 0;
  font-size: 0.85rem;
  line-height: 1.5;
}

.accuracy-notice {
  margin: 0;
  padding: 10px 12px;
  border-left: 3px solid #d97706;
  background: rgba(217, 119, 6, 0.08);
  border-radius: 4px;
  font-size: 0.8rem;
  line-height: 1.5;
}

.license-info {
  font-size: 0.75rem;
  opacity: 0.7;
}

.selector-state {
  padding: 12px;
  font-size: 0.85rem;
  opacity: 0.85;
}

.error-state {
  border: 1px solid rgba(220, 38, 38, 0.4);
  border-radius: 6px;
}

.error-state p {
  margin: 0 0 12px;
}

.retry-button {
  padding: 8px 14px;
  border: 1px solid rgba(128, 128, 128, 0.4);
  border-radius: 6px;
  background: transparent;
  color: inherit;
  cursor: pointer;
}

.retry-button:hover {
  background: rgba(128, 128, 128, 0.1);
}
</style>
