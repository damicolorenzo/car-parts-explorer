

<script setup lang="ts">
import CarViewer from './components/viewer/CarViewer.vue'

import VehicleSelector from './components/explorer/VehicleSelector.vue'
import ViewerModelSelector from './components/explorer/ViewerModelSelector.vue'

import { useVehicleStore } from './stores/useVehicleStore'

import { useViewerModels } from './composables/useViewerModels'
import { useViewerModelConfig } from './composables/useViewerModelConfig'

// ==================================================
// Vehicle selection
// ==================================================

const { selectedVariantId } = useVehicleStore()

// ==================================================
// Viewer model catalog
// ==================================================

const {
  models,
  selectedModel,
  selectedModelCode,
  loading: catalogLoading,
  error: catalogError,
  selectModel,
  refresh: refreshCatalog,
} = useViewerModels(selectedVariantId)

// ==================================================
// Active rendering configuration
// ==================================================

const {
  config: activeModel,
  loading: configLoading,
  error: configError,
  refresh: refreshConfig,
} = useViewerModelConfig(selectedModel)
</script>



<template>
  <main class="app-container">
    <header class="app-header">
      <h1>Car Parts Explorer</h1>

      <p>
        Explore vehicle components and discover
        compatible replacement parts.
      </p>
    </header>

    <!-- Vehicle selection -->
    <VehicleSelector />

    <!-- Dynamic viewer model selection -->
    <ViewerModelSelector
      :models="models"
      :selected-model-code="selectedModelCode"
      :loading="catalogLoading"
      :error="catalogError"
      @select="selectModel"
      @retry="refreshCatalog"
    />

    <!-- Viewer area -->
    <section
      class="viewer-container"
      :aria-busy="catalogLoading || configLoading"
    >
      <!-- Catalog loading -->
      <div
        v-if="catalogLoading"
        class="viewer-state"
        role="status"
      >
        <h3>Loading viewer catalog</h3>

        <p>Retrieving available 3D models...</p>
      </div>

      <!-- Catalog error -->
      <div
        v-else-if="catalogError"
        class="viewer-state"
      >
        <h3>Viewer unavailable</h3>

        <p>
          Retry loading the catalog using
          the model selector above.
        </p>
      </div>

      <!-- Empty catalog -->
      <div
        v-else-if="models.length === 0"
        class="viewer-state"
      >
        <h3>No available models</h3>

        <p>
          No 3D models are currently available
          for this vehicle.
        </p>
      </div>

      <!-- Configuration loading -->
      <div
        v-else-if="configLoading"
        class="viewer-state"
        role="status"
      >
        <h3>Preparing 3D model</h3>

        <p>Retrieving component mappings...</p>
      </div>

      <!-- Configuration error -->
      <div
        v-else-if="configError"
        class="viewer-state"
        role="alert"
      >
        <h3>Unable to prepare model</h3>

        <p>{{ configError }}</p>

        <button
          type="button"
          class="retry-button"
          @click="refreshConfig"
        >
          Retry
        </button>
      </div>

      <!-- Active 3D viewer -->
      <CarViewer
        v-else-if="activeModel"
        :key="activeModel.id"
        :model="activeModel"
      />

      <!-- No selected model -->
      <div
        v-else
        class="viewer-state"
      >
        <h3>Select a 3D model</h3>

        <p>
          Choose an available model to start
          exploring its components.
        </p>
      </div>
    </section>
  </main>
</template>


<style scoped>
.app {
  height: 100vh;
  display: flex;
  flex-direction: column;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 20px;
  background: #0f172a;
  color: white;
}

.toolbar select {
  padding: 8px 12px;
  border: 1px solid #475569;
  border-radius: 6px;
  background: #1e293b;
  color: white;
}


.app-container {
  display: flex;
  flex-direction: column;
  gap: 20px;
  width: 100%;
  max-width: 1600px;
  margin: 0 auto;
  padding: 20px;
  box-sizing: border-box;
}

.app-header h1 {
  margin: 0 0 8px;
}

.app-header p {
  margin: 0;
  opacity: 0.75;
}

.viewer-container {
  width: 100%;
  min-width: 0;
}

.viewer-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  min-height: 400px;
  padding: 24px;
  box-sizing: border-box;
  border: 1px solid rgba(128, 128, 128, 0.3);
  border-radius: 10px;
  text-align: center;
}

.viewer-state h3 {
  margin: 0;
  font-size: 1.1rem;
}

.viewer-state p {
  margin: 0;
  font-size: 0.9rem;
  opacity: 0.75;
}

.retry-button {
  padding: 8px 16px;
  border: 1px solid rgba(128, 128, 128, 0.4);
  border-radius: 6px;
  background: transparent;
  color: inherit;
  cursor: pointer;
}

.retry-button:hover {
  background: rgba(128, 128, 128, 0.1);
}

@media (max-width: 768px) {
  .app-container {
    padding: 12px;
    gap: 12px;
  }

  .viewer-state {
    min-height: 300px;
  }
}

</style>
