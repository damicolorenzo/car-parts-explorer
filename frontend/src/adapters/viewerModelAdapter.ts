
import type {
  ViewerModelResponse,
  ViewerMeshResponse,
  ComponentResponse,
} from '../types/catalog'

import type {
  AutomotiveComponent,
  ComponentTechnicalInfo,
} from '../types/automotive'

import type {
  ViewerModelConfig,
} from '../types/viewer'

import { viewerModels } from '../data/models'

type ComponentCategory = AutomotiveComponent['category']

// ==================================================
// Component identifier conversion
// ==================================================

export function toComponentId(code: string): string {
  return code
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
}

// ==================================================
// Component category resolution
// ==================================================

function resolveComponentCategory(
  component: ComponentResponse,
  model: ViewerModelResponse,
  localComponent?: AutomotiveComponent,
): ComponentCategory {
  if (localComponent) {
    return localComponent.category
  }

  if (model.category === 'BRAKES') {
    return 'brakes'
  }

  if (model.category === 'SUSPENSION') {
    return 'suspension'
  }

  if (model.category === 'EXTERIOR') {
    const code = component.code.toUpperCase()

    if (
      code.includes('WINDSHIELD')
      || code.includes('WINDOW')
      || code.includes('GLASS')
      || code.includes('WINDSCREEN')
    ) {
      return 'glass'
    }

    if (
      code.includes('HEADLIGHT')
      || code.includes('TAILLIGHT')
      || code.includes('FOG_LIGHT')
      || code.includes('INDICATOR')
    ) {
      return 'lighting'
    }

    if (
      code.includes('WHEEL')
      || code.includes('TIRE')
      || code.includes('TYRE')
      || code.includes('RIM')
    ) {
      return 'wheels'
    }

    return 'body'
  }

  return 'other'
}

// ==================================================
// Technical information
// ==================================================

function buildTechnicalInfo(
  component: ComponentResponse,
  localComponent?: AutomotiveComponent,
): ComponentTechnicalInfo {
  const localInfo = localComponent?.technicalInfo

  const technicalInfo: ComponentTechnicalInfo = {
    description:
      component.description
      ?? localInfo?.description
      ?? '',

    function:
      component.functionDescription
      ?? localInfo?.function
      ?? '',
  }

  const material =
    component.material
    ?? localInfo?.material

  if (material !== undefined && material !== null) {
    technicalInfo.material = material
  }

  if (localInfo?.maintenance) {
    technicalInfo.maintenance = [
      ...localInfo.maintenance,
    ]
  }

  if (localInfo?.oemPartNumber) {
    technicalInfo.oemPartNumber =
      localInfo.oemPartNumber
  }

  if (localInfo?.compatibilityNotes) {
    technicalInfo.compatibilityNotes =
      localInfo.compatibilityNotes
  }

  return technicalInfo
}

// ==================================================
// Local rendering configuration
// ==================================================

function findLocalConfiguration(
  modelCode: string,
): ViewerModelConfig | undefined {
  return viewerModels.find(
    config => config.id === modelCode,
  )
}

// ==================================================
// Mesh mapping conversion
// ==================================================

export function toAutomotiveComponents(
  model: ViewerModelResponse,
  mappings: readonly ViewerMeshResponse[],
): AutomotiveComponent[] {
  const localConfig =
    findLocalConfiguration(model.code)

  const componentsById =
    new Map<string, AutomotiveComponent>()

  const componentIdsByCode =
    new Map<string, string>()

  const meshOwners =
    new Map<string, string>()

  for (const mapping of mappings) {
    if (mapping.viewerModelId !== model.code) {
      throw new Error(
        `Mesh "${mapping.meshName}" belongs to `
        + `another viewer model.`,
      )
    }

    if (!mapping.meshName.trim()) {
      throw new Error(
        `Empty mesh name in model "${model.code}".`,
      )
    }

    const component = mapping.component

    const componentId =
      toComponentId(component.code)

    if (!componentId) {
      throw new Error(
        `Invalid component code: "${component.code}".`,
      )
    }

    const existingOwner =
      componentIdsByCode.get(componentId)

    if (
      existingOwner !== undefined
      && existingOwner !== component.id
    ) {
      throw new Error(
        `Duplicate normalized component ID: `
        + `"${componentId}".`,
      )
    }

    componentIdsByCode.set(
      componentId,
      component.id,
    )

    const meshOwner =
      meshOwners.get(mapping.meshName)

    if (
      meshOwner !== undefined
      && meshOwner !== component.id
    ) {
      throw new Error(
        `Mesh "${mapping.meshName}" is associated `
        + `with multiple components.`,
      )
    }

    meshOwners.set(
      mapping.meshName,
      component.id,
    )

    const existingComponent =
      componentsById.get(component.id)

    if (existingComponent) {
      if (
        !existingComponent.meshNames.includes(
          mapping.meshName,
        )
      ) {
        existingComponent.meshNames.push(
          mapping.meshName,
        )
      }

      continue
    }

    const localComponent =
      localConfig?.components.find(
        item => item.id === componentId,
      )

    const automotiveComponent: AutomotiveComponent = {
      id: componentId,

      name: component.name,

      category: resolveComponentCategory(
        component,
        model,
        localComponent,
      ),

      meshNames: [mapping.meshName],

      technicalInfo: buildTechnicalInfo(
        component,
        localComponent,
      ),
    }

    componentsById.set(
      component.id,
      automotiveComponent,
    )
  }

  return Array.from(componentsById.values())
}

// ==================================================
// Viewer model configuration conversion
// ==================================================

export function toViewerModelConfig(
  model: ViewerModelResponse,
  mappings: readonly ViewerMeshResponse[],
): ViewerModelConfig {
  const localConfig =
    findLocalConfiguration(model.code)

  const components =
    toAutomotiveComponents(model, mappings)

  const config: ViewerModelConfig = {
    id: model.code,

    name: model.name,

    modelType:
      model.modelType === 'GLTF'
        ? 'gltf'
        : 'procedural',

    components,

    showLabelsByDefault:
      localConfig?.showLabelsByDefault ?? false,
  }

  switch (model.modelType) {
    case 'GLTF': {
      if (!model.assetPath?.trim()) {
        throw new Error(
          `Missing asset path for viewer model `
          + `"${model.code}".`,
        )
      }

      config.modelPath = model.assetPath

      break
    }

    case 'PROCEDURAL': {
      if (!model.proceduralKey?.trim()) {
        throw new Error(
          `Missing procedural key for viewer model `
          + `"${model.code}".`,
        )
      }

      config.proceduralKey = model.proceduralKey

      break
    }

    default:
      throw new Error(
        `Unsupported viewer model type: `
        + `${model.modelType}`,
      )
  }

  if (localConfig?.explodedView) {
    config.explodedView =
      localConfig.explodedView
  }

  return config
}
