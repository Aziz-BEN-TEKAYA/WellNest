package tn.esprit.apigateway.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FallbackControllerTest {

    private final FallbackController controller = new FallbackController();

    @Test
    void chaqueMicroserviceAUnMessageDeRepli() {
        assertThat(FallbackController.SERVICES).containsOnlyKeys("nutrition", "physical-activity", "health-profile",
                "sleep-wellness", "caregiver-social", "store", "ai-engine");
    }

    @Test
    void repondEn503AvecLeNomDuService() {
        ResponseEntity<Map<String, Object>> response = controller.fallback("store").block();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).containsEntry("service", "store").containsEntry("degraded", true);
        assertThat((String) response.getBody().get("message")).contains("« Boutique »");
    }

    @Test
    void serviceInconnuMessageGenerique() {
        ResponseEntity<Map<String, Object>> response = controller.fallback("autre").block();

        assertThat((String) response.getBody().get("message")).startsWith("Ce service est temporairement indisponible");
    }
}
