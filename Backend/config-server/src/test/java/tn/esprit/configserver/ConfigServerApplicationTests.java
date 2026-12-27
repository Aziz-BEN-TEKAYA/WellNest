package tn.esprit.configserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
class ConfigServerApplicationTests {

    @LocalServerPort
    int port;

    @Test
    @SuppressWarnings("unchecked")
    void sertLaConfigurationCommuneSansSaPropreConfiguration() {
        Map<String, Object> env = RestClient.create("http://localhost:" + port)
                .get().uri("/MS2/default").retrieve().body(Map.class);

        String sources = String.valueOf(env.get("propertySources"));
        assertThat(sources).contains("kafka:29092", "eureka-server:8761");
        // Le serveur ne publie pas son propre application.properties
        assertThat(sources).doesNotContain("8890");
    }
}
