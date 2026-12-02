package com.carparts.backend.repository;

import com.carparts.backend.entity.ViewerMesh;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

import java.util.Optional;
import java.util.UUID;

public interface ViewerMeshRepository
        extends JpaRepository<ViewerMesh, UUID> {

    Optional<ViewerMesh> findByViewerModelIdAndMeshName(
            String viewerModelId,
            String meshName
    );

    @Query("""
        SELECT mesh
        FROM ViewerMesh mesh
        JOIN FETCH mesh.component
        WHERE mesh.viewerModelId = :viewerModelCode
        ORDER BY mesh.meshName
        """)
        List<ViewerMesh> findMappingsByViewerModelCode(
        @Param("viewerModelCode") String viewerModelCode
        );
}