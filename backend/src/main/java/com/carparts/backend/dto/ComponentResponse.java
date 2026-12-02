
package com.carparts.backend.dto;

import com.carparts.backend.entity.Component;

import java.util.UUID;

public record ComponentResponse(
    UUID id,
    UUID assemblyId,
    String code,
    String name,
    String description,
    String functionDescription,
    String material
) {

    public static ComponentResponse from(Component component) {

        return new ComponentResponse(
            component.getId(),
            component.getAssembly().getId(),
            component.getCode(),
            component.getName(),
            component.getDescription(),
            component.getFunctionDescription(),
            component.getMaterial()
        );
    }
}