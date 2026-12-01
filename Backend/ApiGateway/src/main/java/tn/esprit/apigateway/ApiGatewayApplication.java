package tn.esprit.apigateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Point d'entree unique de WellNest (port 8888) : chaque requete est transmise au bon
 * microservice, trouve dynamiquement dans Eureka (uri lb://NOM).
 * <p>
 * Routes : application.properties (methode 2) et config/GatewayRoutesConfig (methode 1).
 * {@code @EnableDiscoveryClient} est facultative depuis Spring Cloud Edgware (la dependance
 * eureka-client suffit) ; elle est gardee pour rendre l'intention visible.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }

}
