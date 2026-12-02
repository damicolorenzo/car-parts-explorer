
package com.carparts.backend.dto;

import com.carparts.backend.entity.ViewerModel;
import com.carparts.backend.entity.ViewerModelType;
import com.carparts.backend.entity.ViewerModelCategory;
import com.carparts.backend.entity.ViewerModelAccuracy;

import java.util.UUID;

public record ViewerModelResponse(
    UUID id,
    String code,
    String name,
    String description,
    ViewerModelType modelType,
    ViewerModelCategory category,
    String assetPath,
    String proceduralKey,
    ViewerModelAccuracy accuracyLevel,
    String sourceUrl,
    String license
) {

    public static ViewerModelResponse from(ViewerModel model) {

        return new ViewerModelResponse(
            model.getId(),
            model.getCode(),
            model.getName(),
            model.getDescription(),
            model.getModelType(),
            model.getCategory(),
            model.getAssetPath(),
            model.getProceduralKey(),
            model.getAccuracyLevel(),
            model.getSourceUrl(),
            model.getLicense()
        );
    }
}
