
import * as THREE from 'three'

import { createBrakeAssembly } from './brakeAssembly'
import { createSuspensionAssembly } from './suspensionAssembly'

type ProceduralModelFactory = () => THREE.Group

const proceduralModelRegistry =
  new Map<string, ProceduralModelFactory>([
    ['brake-assembly', createBrakeAssembly],
    ['suspension-assembly', createSuspensionAssembly],
  ])

/**
 * Check whether a procedural geometry factory exists.
 */
export function hasProceduralModel(key: string): boolean {
  return proceduralModelRegistry.has(key)
}

/**
 * Return all registered procedural factory keys.
 */
export function getProceduralModelKeys(): string[] {
  return Array.from(proceduralModelRegistry.keys())
}

/**
 * Create a new procedural model instance.
 */
export function createProceduralModel(
  key: string,
): THREE.Group {
  const factory = proceduralModelRegistry.get(key)

  if (!factory) {
    throw new Error(
      `Unknown procedural model: ${key}`,
    )
  }

  return factory()
}
