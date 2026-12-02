
<script setup lang="ts">
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import * as THREE from 'three'
import ComponentList from '../explorer/ComponentList.vue'
import type { AutomotiveComponent } from '../../types/automotive'
import type { ViewerModelConfig } from '../../types/viewer'
import ComponentInfoPanel from '../explorer/ComponentInfoPanel.vue'
import { ThreeEngine } from '../../engine/ThreeEngine'
import type { OrbitControls } from 'three/addons/controls/OrbitControls.js'
import { ModelManager } from '../../engine/ModelManager'
import { ComponentController } from '../../engine/ComponentController'
import { CameraController } from '../../engine/CameraController'
import { ExplodedViewController } from '../../engine/ExplodedViewController'
import { LabelController } from '../../engine/LabelController'
import ComponentDetailsPanel from './ComponentDetailsPanel.vue'
import { useComponentDetails } from '../../composables/useComponentDetails'
import ReplacementPartsPanel from './ReplacementPartsPanel.vue'
import { useReplacementParts } from '../../composables/useReplacementParts'
import { useVehicleStore } from '../../stores/useVehicleStore'

const props = defineProps<{
  model: ViewerModelConfig
}>()

const container = ref<HTMLDivElement | null>(null)
const selectedPart = ref<string | null>(null)

type GeometryStatus =
  | 'idle'
  | 'loading'
  | 'ready'
  | 'error'

const geometryStatus = ref<GeometryStatus>('idle')

const geometryError = ref<string | null>(null)

const isGeometryReady = computed(() => {
  return geometryStatus.value === 'ready'
})

let engine: ThreeEngine

let renderer: THREE.WebGLRenderer
let scene: THREE.Scene
let camera: THREE.PerspectiveCamera
let controls: OrbitControls

let carModel: THREE.Group | null = null

const raycaster = new THREE.Raycaster()
const pointer = new THREE.Vector2()

let isDisposed = false
let geometryRequestId = 0
const selectedComponentId = ref<string | null>(null)
const hiddenComponentIds = ref<string[]>([])
const isolatedComponentId = ref<string | null>(null)

const explosionAmount = ref(0)

const showLabels = ref(props.model.showLabelsByDefault ?? false)

const selectedComponent = computed(() =>
  props.model.components.find(
    component => component.id === selectedComponentId.value
  ) ?? null
)

const modelManager = new ModelManager()

let componentController: ComponentController | null = null

let cameraController: CameraController | null = null

let explodedViewController: ExplodedViewController | null = null

let labelController: LabelController | null = null

const {
  component: apiComponent,
  loading: apiLoading,
  error: apiError,
  loadComponent,
  clearComponent,
} = useComponentDetails()

const {
  selectedVariantId,
  hasSelectedVehicle,
} = useVehicleStore()

const selectedCatalogComponentId = computed<string | null>(
  () => {
    if (apiLoading.value || apiError.value) {
      return null
    }

    return apiComponent.value?.id ?? null
  },
)

const {
  parts: replacementParts,
  loading: replacementPartsLoading,
  error: replacementPartsError,
  refresh: refreshReplacementParts,
} = useReplacementParts(
  selectedCatalogComponentId,
  selectedVariantId,
)

function clearSelection() {
  componentController?.clearSelection()
  selectedComponentId.value = null
  selectedPart.value = null

  clearComponent()
}


function onPointerClick(event: MouseEvent): void {
  if (
  !isGeometryReady.value
  || !container.value
  || !carModel
) {
  return
}

  const bounds =
    renderer.domElement.getBoundingClientRect()

  if (bounds.width === 0 || bounds.height === 0) {
    return
  }

  pointer.x =
    ((event.clientX - bounds.left) / bounds.width)
    * 2 - 1

  pointer.y =
    -((event.clientY - bounds.top) / bounds.height)
    * 2 + 1

  raycaster.setFromCamera(pointer, camera)

  const intersections = raycaster.intersectObjects(
    componentController?.getSelectableMeshes() ?? [],
    false,
  )

  if (intersections.length === 0) {
    clearSelection()
    return
  }

  const intersection = intersections[0]

  if (!intersection) return

  const mesh = intersection.object as THREE.Mesh

  const component =
    componentController?.selectMesh(mesh) ?? null

  updateSelectedComponent(
    component,
    component?.name ?? getComponentName(mesh),
  )
}


onMounted(() => {
  isDisposed = false

  if (!container.value) return

  engine = new ThreeEngine(container.value)

  renderer = engine.renderer
  scene = engine.scene
  camera = engine.camera
  controls = engine.controls
  cameraController = new CameraController(camera, controls)

  controls.addEventListener('start', onControlsStart)

  renderer.domElement.addEventListener(
    'click',
    onPointerClick
  )

  void loadCarModel()

  engine.start(() => {
  cameraController?.update()

  explodedViewController?.setAmount(explosionAmount.value)
  explodedViewController?.update()
})
})

function onControlsStart() {
  cameraController?.stop()
}


function disposeLoadedModel(): void {
  clearSelection()

  explodedViewController?.dispose()
  explodedViewController = null

  labelController?.dispose()
  labelController = null

  componentController?.dispose()
  componentController = null

  if (carModel) {
    scene.remove(carModel)
    modelManager.dispose(carModel)
    carModel = null
  }

  selectedComponentId.value = null
  selectedPart.value = null
  hiddenComponentIds.value = []
  isolatedComponentId.value = null
  explosionAmount.value = 0
}



onBeforeUnmount(() => {
  isDisposed = true
  geometryRequestId += 1

  if (!engine) return

  renderer.domElement.removeEventListener(
    'click',
    onPointerClick,
  )

  controls.removeEventListener(
    'start',
    onControlsStart,
  )

  cameraController?.dispose()
  cameraController = null

  disposeLoadedModel()

  engine.dispose()
})





async function loadCarModel(): Promise<void> {
  if (
    isDisposed
    || geometryStatus.value === 'loading'
  ) {
    return
  }

  const currentRequestId = ++geometryRequestId

  geometryStatus.value = 'loading'
  geometryError.value = null

  try {
    const model = await modelManager.load(props.model)

    if (
      isDisposed
      || currentRequestId !== geometryRequestId
    ) {
      modelManager.dispose(model)
      return
    }

    disposeLoadedModel()

    carModel = model

    scene.add(carModel)

    componentController = new ComponentController(
      carModel,
      props.model.components,
    )

    labelController = new LabelController(
      props.model.components,
      componentController,
      showLabels.value,
    )

    if (props.model.explodedView) {
      explodedViewController =
        new ExplodedViewController(
          carModel,
          props.model.explodedView,
        )
    }

    modelManager.frameModel(
      carModel,
      camera,
      controls,
    )

    geometryStatus.value = 'ready'

    console.log(
      `${props.model.name} loaded successfully!`,
    )
  } catch (error: unknown) {
    if (
      isDisposed
      || currentRequestId !== geometryRequestId
    ) {
      return
    }

    console.error(
      `Failed to load ${props.model.name}:`,
      error,
    )

    disposeLoadedModel()

    geometryStatus.value = 'error'

    geometryError.value =
      props.model.modelType === 'gltf'
        ? 'Unable to load the 3D model asset.'
        : 'Unable to generate the procedural model.'
  }
}

function retryGeometry(): void {
  if (
    isDisposed
    || geometryStatus.value !== 'error'
  ) {
    return
  }

  void loadCarModel()
}


function getComponentName(mesh: THREE.Mesh): string {
  let current: THREE.Object3D | null = mesh

  while (current && current !== carModel) {
    const name = current.name

    if (
      name &&
      !/^Mesh\d+$/i.test(name) &&
      !/^Object_\d+$/i.test(name)
    ) {
      return name
    }

    current = current.parent
  }

  return mesh.name || 'Unknown component'
}

function selectFromList(component: AutomotiveComponent) {
  if (isolatedComponentId.value !== null) {
    // Leave isolation when choosing a different component.
    exitIsolation()
  }

  if (hiddenComponentIds.value.includes(component.id)) {
    setComponentVisibility(component, true)
  }

  selectComponent(component)
}

function findComponentMeshes(
  component: AutomotiveComponent
): THREE.Mesh[] {
  return componentController?.findMeshes(component) ?? []
}

function selectComponent(
  component: AutomotiveComponent,
): void {
  if (!componentController) return

  componentController.select(component)

  updateSelectedComponent(component)
}

function setComponentVisibility(
  component: AutomotiveComponent,
  visible: boolean
) {
  componentController?.setVisibility(component, visible)

  if (visible) {
    hiddenComponentIds.value =
      hiddenComponentIds.value.filter(id => id !== component.id)
  } else {
    hiddenComponentIds.value = [
      ...new Set([...hiddenComponentIds.value, component.id])
    ]

    if (selectedComponentId.value === component.id) {
      clearSelection()
    }
  }

  labelController?.updateVisibility()
}


function toggleComponentVisibility(
  component: AutomotiveComponent
) {
  const isHidden =
    hiddenComponentIds.value.includes(component.id)

  setComponentVisibility(component, isHidden)
}


function isolateComponent(
  component: AutomotiveComponent,
): void {
  if (!componentController) return

  const meshes = findComponentMeshes(component)

  if (meshes.length === 0) {
    return
  }

  componentController.isolate(component)

  isolatedComponentId.value = component.id

  updateSelectedComponent(component)

  labelController?.updateVisibility()
}


function exitIsolation() {
  componentController?.exitIsolation()
  isolatedComponentId.value = null
  labelController?.updateVisibility()
}

function isolateSelectedComponent() {
  const component = props.model.components.find(
  c => c.id === selectedComponentId.value
)

  if (component) {
    isolateComponent(component)
  }
}


function focusOnComponent(component: AutomotiveComponent) {
  if (!cameraController || !carModel) return

  const meshes = findComponentMeshes(component)

  if (!cameraController.focusOnObjects(meshes)) {
    console.warn(`Cannot focus on ${component.name}`)
  }
}

function focusSelectedComponent() {
  const component = props.model.components.find(
    c => c.id === selectedComponentId.value
  )

  if (component) {
    focusOnComponent(component)
  }
}

function toggleLabels() {
  showLabels.value = !showLabels.value
  labelController?.setVisible(showLabels.value)
}


function loadComponentDetails(
  component: AutomotiveComponent | null,
): void {
  if (!component) {
    clearComponent()
    return
  }

  const meshName = component.meshNames.find(
    name => name.trim().length > 0,
  )

  if (!meshName) {
    clearComponent()
    return
  }

  void loadComponent(
    props.model.id,
    meshName,
  )
}

function updateSelectedComponent(
  component: AutomotiveComponent | null,
  fallbackName: string | null = null,
): void {
  selectedComponentId.value =
    component?.id ?? null

  selectedPart.value =
    component?.name ?? fallbackName

  loadComponentDetails(component)
}


</script>

<template>
  <div class="viewer">
    
<div
  ref="container"
  class="canvas-container"
  :aria-busy="geometryStatus === 'loading'"
>
  <!-- Loading overlay -->
  <div
    v-if="
      geometryStatus === 'idle'
      || geometryStatus === 'loading'
    "
    class="geometry-overlay"
    role="status"
  >
    <div
      class="geometry-spinner"
      aria-hidden="true"
    ></div>

    <h3>Loading 3D model</h3>

    <p>
      Preparing geometry and interactive
      components...
    </p>
  </div>

  <!-- Error overlay -->
  <div
    v-else-if="geometryStatus === 'error'"
    class="geometry-overlay"
    role="alert"
  >
    <div
      class="geometry-error-icon"
      aria-hidden="true"
    >
      !
    </div>

    <h3>Unable to load 3D model</h3>

    <p>{{ geometryError }}</p>

    <button
      type="button"
      class="geometry-retry-button"
      @click.stop="retryGeometry"
    >
      Retry loading model
    </button>
  </div>
</div>


    <div
  class="part-panel"
  :class="{
    'part-panel-disabled': !isGeometryReady,
  }"
  :inert="!isGeometryReady"
>
      <h2>Car Parts Explorer</h2>
      <div class="label-controls">
  <button @click="toggleLabels">
    {{ showLabels ? 'Hide Labels' : 'Show Labels' }}
  </button>
</div>
      <p>Click on a component to inspect it.</p>

      <div v-if="selectedPart" class="selected">
        <strong>Selected component</strong>
        <p>{{ selectedPart }}</p>
      </div>
      <p v-else>No component selected</p>
      <h3>Components</h3>

<ComponentList
  :components="props.model.components"
  :selected-id="selectedComponentId"
  :hidden-ids="hiddenComponentIds"
  @select="selectFromList"
  @toggle-visibility="toggleComponentVisibility"
/>

<ComponentInfoPanel :component="selectedComponent" />
<div class="catalog-details">
<ComponentDetailsPanel
  :component="apiComponent"
  :loading="apiLoading"
  :error="apiError"
/>

<ReplacementPartsPanel
  :parts="replacementParts"
  :loading="replacementPartsLoading"
  :error="replacementPartsError"
  :has-selected-component="selectedCatalogComponentId !== null"
  :has-selected-vehicle="hasSelectedVehicle"
  @retry="refreshReplacementParts"
/>
</div>
<div class="isolation-controls">
  <button
    v-if="isolatedComponentId"
    @click="exitIsolation"
  >
    Show Full Car
  </button>

  <button
    v-else-if="selectedComponentId"
    @click="isolateSelectedComponent"
  >
    Isolate Component
  </button>
  
  <button
  v-if="selectedComponentId"
  class="focus-button"
  @click="focusSelectedComponent"
>
  Focus on Component
</button>
</div>    

<div
  v-if="props.model.explodedView"
  class="explosion-controls"
>
  <label for="explosion-slider">
    Exploded View: {{ Math.round(explosionAmount * 100) }}%
  </label>

  <input
    id="explosion-slider"
    v-model.number="explosionAmount"
    type="range"
    min="0"
    max="1"
    step="0.01"
  />

  <button @click="explosionAmount = 0">
    Reset Assembly
  </button>

</div>
</div>
  </div>
</template>

<style scoped>
.viewer {
  display: flex;
  width: 100%;
  height: 100%;
  min-height: 0;
  background: #101827;
  color: white;
}

.canvas-container {
  flex: 1;
  min-width: 0;
  position: relative;
}

.part-panel {
  width: 300px;
  padding: 24px;
  background: #1e293b;
  box-sizing: border-box;
  overflow-y: auto;
}

.selected {
  margin-top: 24px;
  padding: 16px;
  background: #334155;
  border-radius: 8px;
}

@media (max-width: 700px) {
  .viewer {
    flex-direction: column;
  }

  .canvas-container {
    min-height: 60vh;
  }

  .part-panel {
    width: 100%;
  }
}

.isolation-controls {
  margin-top: 16px;
}

.isolation-controls button {
  width: 100%;
  padding: 12px;
  border: none;
  border-radius: 8px;
  background: #2563eb;
  color: white;
  font-weight: 600;
  cursor: pointer;
}

.isolation-controls button:hover {
  background: #1d4ed8;
}

.focus-button {
  width: 100%;
  margin-top: 10px;
  padding: 12px;
  border: none;
  border-radius: 8px;
  background: #0d9488;
  color: white;
  font-weight: 600;
  cursor: pointer;
}

.focus-button:hover {
  background: #0f766e;
}

.explosion-controls {
  margin-top: 20px;
  padding: 16px;
  border-radius: 8px;
  background: #334155;
}

.explosion-controls label {
  display: block;
  margin-bottom: 12px;
  font-size: 14px;
}

.explosion-controls input {
  width: 100%;
  cursor: pointer;
}

.explosion-controls button {
  width: 100%;
  margin-top: 12px;
  padding: 10px;
  border: 1px solid #64748b;
  border-radius: 6px;
  background: #1e293b;
  color: white;
  cursor: pointer;
}


.label-controls {
  margin: 16px 0;
}

.label-controls button {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid #475569;
  border-radius: 6px;
  background: #334155;
  color: white;
  font-weight: 600;
  cursor: pointer;
}

.label-controls button:hover {
  background: #475569;
}

.catalog-details {
  display: flex;
  flex-direction: column;
  gap: 1rem;
  min-width: 0;
}

.geometry-overlay {
  position: absolute;
  inset: 0;
  z-index: 10;

  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;

  padding: 24px;
  box-sizing: border-box;

  background: #101827;
  color: #f8fafc;
  text-align: center;
}

.geometry-overlay h3 {
  margin: 0;
  font-size: 1.15rem;
}

.geometry-overlay p {
  margin: 0;
  max-width: 360px;
  color: #94a3b8;
  font-size: 0.9rem;
  line-height: 1.5;
}

.geometry-spinner {
  width: 40px;
  height: 40px;

  border: 3px solid #334155;
  border-top-color: #60a5fa;
  border-radius: 50%;

  animation: geometry-spin 0.8s linear infinite;
}

@keyframes geometry-spin {
  to {
    transform: rotate(360deg);
  }
}

.geometry-error-icon {
  display: flex;
  align-items: center;
  justify-content: center;

  width: 44px;
  height: 44px;

  border: 2px solid #f59e0b;
  border-radius: 50%;

  color: #f59e0b;
  font-size: 1.5rem;
  font-weight: 700;
}

.geometry-retry-button {
  padding: 10px 18px;

  border: none;
  border-radius: 6px;

  background: #2563eb;
  color: white;

  font-weight: 600;
  cursor: pointer;
}

.geometry-retry-button:hover {
  background: #1d4ed8;
}

.part-panel-disabled {
  opacity: 0.45;
  pointer-events: none;
}

@media (prefers-reduced-motion: reduce) {
  .geometry-spinner {
    animation: none;
  }
}

</style>
