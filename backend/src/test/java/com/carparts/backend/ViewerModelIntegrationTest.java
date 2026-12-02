
package com.carparts.backend;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class ViewerModelIntegrationTest {

    private static final String BASE_URL = "/api/v1";

    private static final String BRAKE_MODEL = "brake-assembly";
    private static final String SUSPENSION_MODEL = "suspension-assembly";
    private static final String EXTERIOR_MODEL = "golf7-exterior";

    @Container
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17")
                    .withDatabaseName("car_parts_test")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(
            DynamicPropertyRegistry registry
    ) {
        registry.add(
                "spring.datasource.url",
                postgres::getJdbcUrl
        );

        registry.add(
                "spring.datasource.username",
                postgres::getUsername
        );

        registry.add(
                "spring.datasource.password",
                postgres::getPassword
        );
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // ==================================================
    // Helper methods
    // ==================================================

    private UUID getSeededVariantId() {
        return jdbcTemplate.queryForObject("""
                SELECT vv.id
                FROM vehicle_variants vv
                JOIN vehicle_generations vg
                    ON vg.id = vv.generation_id
                JOIN vehicle_models vm
                    ON vm.id = vg.vehicle_model_id
                JOIN manufacturers mf
                    ON mf.id = vm.manufacturer_id
                WHERE mf.name = 'Volkswagen'
                  AND vm.name = 'Golf'
                  AND vg.name = 'Golf VII'
                  AND vv.displacement_cc = 1598
                  AND vv.power_kw = 77
                """, UUID.class);
    }

    private UUID getGenerationId(UUID variantId) {
        return jdbcTemplate.queryForObject("""
                SELECT generation_id
                FROM vehicle_variants
                WHERE id = ?
                """, UUID.class, variantId);
    }

    private UUID getViewerModelId(String code) {
        return jdbcTemplate.queryForObject("""
                SELECT id
                FROM viewer_models
                WHERE code = ?
                """, UUID.class, code);
    }

    private UUID createUnrelatedVariant() {

        UUID manufacturerId = UUID.randomUUID();
        UUID modelId = UUID.randomUUID();
        UUID generationId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();

        jdbcTemplate.update("""
                INSERT INTO manufacturers (
                    id, name
                )
                VALUES (?, ?)
                """,
                manufacturerId,
                "Integration Test Manufacturer"
        );

        jdbcTemplate.update("""
                INSERT INTO vehicle_models (
                    id, manufacturer_id, name
                )
                VALUES (?, ?, ?)
                """,
                modelId,
                manufacturerId,
                "Integration Test Model"
        );

        jdbcTemplate.update("""
                INSERT INTO vehicle_generations (
                    id, vehicle_model_id, name
                )
                VALUES (?, ?, ?)
                """,
                generationId,
                modelId,
                "Integration Test Generation"
        );

        jdbcTemplate.update("""
                INSERT INTO vehicle_variants (
                    id, generation_id, name
                )
                VALUES (?, ?, ?)
                """,
                variantId,
                generationId,
                "Integration Test Variant"
        );

        return variantId;
    }

    private UUID createViewerModel(
            String code,
            String category,
            boolean enabled,
            boolean globalFallback
    ) {
        UUID id = UUID.randomUUID();

        jdbcTemplate.update("""
                INSERT INTO viewer_models (
                    id,
                    code,
                    name,
                    description,
                    model_type,
                    category,
                    procedural_key,
                    accuracy_level,
                    enabled,
                    global_fallback
                )
                VALUES (
                    ?, ?, ?, ?,
                    'PROCEDURAL',
                    ?, ?,
                    'GENERIC',
                    ?, ?
                )
                """,
                id,
                code,
                "Integration Test " + code,
                "Temporary integration test model",
                category,
                BRAKE_MODEL,
                enabled,
                globalFallback
        );

        return id;
    }

    private void associateWithVariant(
            UUID variantId,
            UUID viewerModelId
    ) {
        jdbcTemplate.update("""
                INSERT INTO variant_viewer_models (
                    vehicle_variant_id,
                    viewer_model_id
                )
                VALUES (?, ?)
                """,
                variantId,
                viewerModelId
        );
    }

    private void associateWithGeneration(
            UUID generationId,
            UUID viewerModelId
    ) {
        jdbcTemplate.update("""
                INSERT INTO generation_viewer_models (
                    generation_id,
                    viewer_model_id
                )
                VALUES (?, ?)
                """,
                generationId,
                viewerModelId
        );
    }

    private void disableViewerModel(String code) {
        jdbcTemplate.update("""
                UPDATE viewer_models
                SET enabled = FALSE
                WHERE code = ?
                """, code);
    }

    private ResultActions resolveVariant(UUID variantId)
            throws Exception {

        return mockMvc.perform(
                get(
                        BASE_URL
                                + "/variants/{variantId}/viewer-models",
                        variantId
                )
        );
    }

    // ==================================================
    // 1. Viewer model catalog
    // ==================================================

    @Test
    void shouldReturnAllSeededViewerModels()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/viewer-models")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath(
                        "$[*].code",
                        containsInAnyOrder(
                                BRAKE_MODEL,
                                SUSPENSION_MODEL,
                                EXTERIOR_MODEL
                        )
                ));
    }

    @Test
    void shouldReturnGolfExteriorMetadata()
            throws Exception {

        mockMvc.perform(
                        get(
                                BASE_URL + "/viewer-models/{code}",
                                EXTERIOR_MODEL
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code")
                        .value(EXTERIOR_MODEL))
                .andExpect(jsonPath("$.modelType")
                        .value("GLTF"))
                .andExpect(jsonPath("$.category")
                        .value("EXTERIOR"))
                .andExpect(jsonPath("$.assetPath")
                        .value("/models/golf7/exterior.glb"))
                .andExpect(jsonPath("$.proceduralKey")
                        .value(nullValue()))
                .andExpect(jsonPath("$.accuracyLevel")
                        .value("REPRESENTATIVE"));
    }

    @Test
    void shouldReturnBrakeAssemblyMetadata()
            throws Exception {

        mockMvc.perform(
                        get(
                                BASE_URL + "/viewer-models/{code}",
                                BRAKE_MODEL
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code")
                        .value(BRAKE_MODEL))
                .andExpect(jsonPath("$.modelType")
                        .value("PROCEDURAL"))
                .andExpect(jsonPath("$.category")
                        .value("BRAKES"))
                .andExpect(jsonPath("$.proceduralKey")
                        .value(BRAKE_MODEL))
                .andExpect(jsonPath("$.assetPath")
                        .value(nullValue()))
                .andExpect(jsonPath("$.accuracyLevel")
                        .value("GENERIC"));
    }

    @Test
    void shouldReturnSuspensionAssemblyMetadata()
            throws Exception {

        mockMvc.perform(
                        get(
                                BASE_URL + "/viewer-models/{code}",
                                SUSPENSION_MODEL
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code")
                        .value(SUSPENSION_MODEL))
                .andExpect(jsonPath("$.modelType")
                        .value("PROCEDURAL"))
                .andExpect(jsonPath("$.category")
                        .value("SUSPENSION"))
                .andExpect(jsonPath("$.proceduralKey")
                        .value(SUSPENSION_MODEL))
                .andExpect(jsonPath("$.assetPath")
                        .value(nullValue()))
                .andExpect(jsonPath("$.accuracyLevel")
                        .value("GENERIC"));
    }

    @Test
    void shouldReturn404ForUnknownViewerModel()
            throws Exception {

        mockMvc.perform(
                        get(
                                BASE_URL + "/viewer-models/{code}",
                                "unknown-viewer-model"
                        )
                )
                .andExpect(status().isNotFound());
    }

    // ==================================================
    // 2. Viewer mesh mappings
    // ==================================================

    @Test
    void shouldReturnGolfExteriorMeshMappings()
            throws Exception {

        mockMvc.perform(
                        get(
                                BASE_URL
                                        + "/viewer-models/{code}/meshes",
                                EXTERIOR_MODEL
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath(
                        "$[*].meshName",
                        containsInAnyOrder(
                                "bonnet_ok1",
                                "door_lf_ok1",
                                "bump_fro01_1",
                                "bump_rea01_1",
                                "windscre01_1"
                        )
                ))
                .andExpect(jsonPath(
                        "$[*].component.code",
                        containsInAnyOrder(
                                "HOOD",
                                "FRONT_LEFT_DOOR",
                                "FRONT_BUMPER",
                                "REAR_BUMPER",
                                "WINDSHIELD"
                        )
                ))
                .andExpect(jsonPath(
                        "$[*].viewerModelId",
                        everyItem(is(EXTERIOR_MODEL))
                ));
    }

    @Test
    void shouldReturnBrakeMeshMappings()
            throws Exception {

        mockMvc.perform(
                        get(
                                BASE_URL
                                        + "/viewer-models/{code}/meshes",
                                BRAKE_MODEL
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath(
                        "$[*].meshName",
                        containsInAnyOrder(
                                "brake-disc",
                                "wheel-hub",
                                "brake-caliper"
                        )
                ));
    }

    @Test
    void shouldReturnSuspensionMeshMappings()
            throws Exception {

        mockMvc.perform(
                        get(
                                BASE_URL
                                        + "/viewer-models/{code}/meshes",
                                SUSPENSION_MODEL
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath(
                        "$[*].meshName",
                        containsInAnyOrder(
                                "shock-absorber",
                                "coil-spring",
                                "strut-mount",
                                "steering-knuckle",
                                "lower-control-arm"
                        )
                ));
    }

    @Test
    void shouldReturn404ForUnknownModelMeshes()
            throws Exception {

        mockMvc.perform(
                        get(
                                BASE_URL
                                        + "/viewer-models/{code}/meshes",
                                "unknown-viewer-model"
                        )
                )
                .andExpect(status().isNotFound());
    }

    // ==================================================
    // 3. Vehicle-specific resolution
    // ==================================================

    @Test
    void shouldResolveGolfModelsThroughGeneration()
            throws Exception {

        UUID variantId = getSeededVariantId();

        resolveVariant(variantId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath(
                        "$[*].model.code",
                        containsInAnyOrder(
                                BRAKE_MODEL,
                                SUSPENSION_MODEL,
                                EXTERIOR_MODEL
                        )
                ))
                .andExpect(jsonPath(
                        "$[*].associationLevel",
                        everyItem(is("GENERATION"))
                ));
    }

    @Test
    void shouldReturn404ForUnknownVariant()
            throws Exception {

        resolveVariant(UUID.randomUUID())
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn400ForInvalidVariantId()
            throws Exception {

        mockMvc.perform(
                        get(
                                BASE_URL
                                        + "/variants/{variantId}/viewer-models",
                                "invalid-uuid"
                        )
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnGlobalFallbacksForUnrelatedVehicle()
            throws Exception {

        UUID variantId = createUnrelatedVariant();

        resolveVariant(variantId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath(
                        "$[*].model.code",
                        containsInAnyOrder(
                                BRAKE_MODEL,
                                SUSPENSION_MODEL
                        )
                ))
                .andExpect(jsonPath(
                        "$[*].associationLevel",
                        everyItem(is("GLOBAL_FALLBACK"))
                ))
                .andExpect(jsonPath(
                        "$[*].model.accuracyLevel",
                        everyItem(is("GENERIC"))
                ));
    }

    // ==================================================
    // 4. Association priority and deduplication
    // ==================================================

    @Test
    void shouldPrioritizeVariantAssociation()
            throws Exception {

        UUID variantId = getSeededVariantId();

        associateWithVariant(
                variantId,
                getViewerModelId(BRAKE_MODEL)
        );

        resolveVariant(variantId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath(
                        "$[?(@.model.code == 'brake-assembly')]"
                                + ".associationLevel",
                        contains("VARIANT")
                ))
                .andExpect(jsonPath(
                        "$[?(@.model.code == 'golf7-exterior')]"
                                + ".associationLevel",
                        contains("GENERATION")
                ));
    }

    @Test
    void shouldNotReturnDuplicateModels()
            throws Exception {

        UUID variantId = getSeededVariantId();

        associateWithVariant(
                variantId,
                getViewerModelId(BRAKE_MODEL)
        );

        associateWithVariant(
                variantId,
                getViewerModelId(SUSPENSION_MODEL)
        );

        associateWithVariant(
                variantId,
                getViewerModelId(EXTERIOR_MODEL)
        );

        resolveVariant(variantId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath(
                        "$[*].model.code",
                        containsInAnyOrder(
                                BRAKE_MODEL,
                                SUSPENSION_MODEL,
                                EXTERIOR_MODEL
                        )
                ))
                .andExpect(jsonPath(
                        "$[*].associationLevel",
                        everyItem(is("VARIANT"))
                ));
    }

    @Test
    void shouldSuppressFallbackForExplicitCategory()
            throws Exception {

        UUID variantId = createUnrelatedVariant();

        UUID customBrakeId = createViewerModel(
                "test-specific-brakes",
                "BRAKES",
                true,
                false
        );

        associateWithVariant(
                variantId,
                customBrakeId
        );

        resolveVariant(variantId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath(
                        "$[*].model.code",
                        containsInAnyOrder(
                                "test-specific-brakes",
                                SUSPENSION_MODEL
                        )
                ))
                .andExpect(jsonPath(
                        "$[?(@.model.code == 'test-specific-brakes')]"
                                + ".associationLevel",
                        contains("VARIANT")
                ))
                .andExpect(jsonPath(
                        "$[?(@.model.code == 'suspension-assembly')]"
                                + ".associationLevel",
                        contains("GLOBAL_FALLBACK")
                ));
    }

    // ==================================================
    // 5. Disabled model behavior
    // ==================================================

    @Test
    void shouldExcludeDisabledModelsFromCatalogAndResolution()
            throws Exception {

        UUID variantId = getSeededVariantId();

        associateWithVariant(
                variantId,
                getViewerModelId(BRAKE_MODEL)
        );

        disableViewerModel(BRAKE_MODEL);

        mockMvc.perform(
                        get(BASE_URL + "/viewer-models")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath(
                        "$[*].code",
                        containsInAnyOrder(
                                EXTERIOR_MODEL,
                                SUSPENSION_MODEL
                        )
                ));

        resolveVariant(variantId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath(
                        "$[*].model.code",
                        containsInAnyOrder(
                                EXTERIOR_MODEL,
                                SUSPENSION_MODEL
                        )
                ));

        UUID unrelatedVariantId = createUnrelatedVariant();

        resolveVariant(unrelatedVariantId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].model.code")
                        .value(SUSPENSION_MODEL))
                .andExpect(jsonPath("$[0].associationLevel")
                        .value("GLOBAL_FALLBACK"));
    }

    @Test
    void shouldReturn404ForDisabledViewerModel()
            throws Exception {

        disableViewerModel(EXTERIOR_MODEL);

        mockMvc.perform(
                        get(
                                BASE_URL + "/viewer-models/{code}",
                                EXTERIOR_MODEL
                        )
                )
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        get(
                                BASE_URL
                                        + "/viewer-models/{code}/meshes",
                                EXTERIOR_MODEL
                        )
                )
                .andExpect(status().isNotFound());
    }

    // ==================================================
    // 6. Multiple explicit models in the same category
    // ==================================================

    @Test
    void shouldPreserveMultipleExplicitModelsInSameCategory()
            throws Exception {

        UUID variantId = getSeededVariantId();
        UUID generationId = getGenerationId(variantId);

        UUID customGenerationBrakeId = createViewerModel(
                "test-generation-brakes",
                "BRAKES",
                true,
                false
        );

        UUID customVariantBrakeId = createViewerModel(
                "test-variant-brakes",
                "BRAKES",
                true,
                false
        );

        associateWithGeneration(
                generationId,
                customGenerationBrakeId
        );

        associateWithVariant(
                variantId,
                customVariantBrakeId
        );

        resolveVariant(variantId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath(
                        "$[*].model.code",
                        containsInAnyOrder(
                                BRAKE_MODEL,
                                SUSPENSION_MODEL,
                                EXTERIOR_MODEL,
                                "test-generation-brakes",
                                "test-variant-brakes"
                        )
                ))
                .andExpect(jsonPath(
                        "$[?(@.model.code == 'test-generation-brakes')]"
                                + ".associationLevel",
                        contains("GENERATION")
                ))
                .andExpect(jsonPath(
                        "$[?(@.model.code == 'test-variant-brakes')]"
                                + ".associationLevel",
                        contains("VARIANT")
                ));
    }

    // ==================================================
    // 7. Exterior component resolution
    // ==================================================

    @Test
    void shouldResolveGolfHoodMesh()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/viewer-meshes/resolve")
                                .param(
                                        "viewerModelId",
                                        EXTERIOR_MODEL
                                )
                                .param(
                                        "meshName",
                                        "bonnet_ok1"
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewerModelId")
                        .value(EXTERIOR_MODEL))
                .andExpect(jsonPath("$.meshName")
                        .value("bonnet_ok1"))
                .andExpect(jsonPath("$.component.code")
                        .value("HOOD"))
                .andExpect(jsonPath("$.component.name")
                        .value("Hood"))
                .andExpect(jsonPath("$.component.id")
                        .isNotEmpty())
                .andExpect(jsonPath("$.component.assemblyId")
                        .isNotEmpty())
                .andExpect(jsonPath("$.component.description")
                        .isNotEmpty())
                .andExpect(jsonPath("$.component.functionDescription")
                        .isNotEmpty());
    }
}