
package com.carparts.backend.dto;

import com.carparts.backend.service.model.ResolvedViewerModel;
import com.carparts.backend.service.model.ViewerModelAssociationLevel;

public record ResolvedViewerModelResponse(
    ViewerModelAssociationLevel associationLevel,
    ViewerModelResponse model
) {

    public static ResolvedViewerModelResponse from(
            ResolvedViewerModel resolved
    ) {
        return new ResolvedViewerModelResponse(
            resolved.associationLevel(),
            ViewerModelResponse.from(resolved.model())
        );
    }
}
