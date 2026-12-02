
package com.carparts.backend.controller;

import com.carparts.backend.dto.ViewerModelResponse;
import com.carparts.backend.dto.ResolvedViewerModelResponse;
import com.carparts.backend.dto.ViewerMeshResponse;

import com.carparts.backend.service.ViewerModelService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ViewerModelController {

    private final ViewerModelService viewerModelService;

    public ViewerModelController(
            ViewerModelService viewerModelService
    ) {
        this.viewerModelService = viewerModelService;
    }

    @GetMapping("/viewer-models")
    public List<ViewerModelResponse> getViewerModels() {

        return viewerModelService
            .getViewerModels()
            .stream()
            .map(ViewerModelResponse::from)
            .toList();
    }

    @GetMapping("/viewer-models/{code}")
    public ViewerModelResponse getViewerModel(
            @PathVariable("code") String code
    ) {
        return ViewerModelResponse.from(
            viewerModelService.getViewerModel(code)
        );
    }

    @GetMapping("/viewer-models/{code}/meshes")
    public List<ViewerMeshResponse> getViewerModelMeshes(
            @PathVariable("code") String code
    ) {
        return viewerModelService.getViewerModelMeshes(code);
    }

    @GetMapping("/variants/{variantId}/viewer-models")
    public List<ResolvedViewerModelResponse> getVariantViewerModels(
            @PathVariable("variantId") UUID variantId
    ) {
        return viewerModelService
            .resolveForVariant(variantId)
            .stream()
            .map(ResolvedViewerModelResponse::from)
            .toList();
    }
}
