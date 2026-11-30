package tn.esprit.apigateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Pas d'Eureka pendant les tests : on verifie seulement que la Gateway et ses routes se chargent.
@SpringBootTest(properties = "eureka.client.enabled=false")
class ApiGatewayApplicationTests {

    @Test
    void contextLoads() {
    }

}
