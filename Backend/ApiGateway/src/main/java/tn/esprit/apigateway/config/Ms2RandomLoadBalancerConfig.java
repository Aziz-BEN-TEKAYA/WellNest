package tn.esprit.apigateway.config;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Strategie Random pour MS2, referencee par {@link LoadBalancerConfig}.
 * <p>
 * ATTENTION : PAS de {@code @Configuration} sur cette classe. Si Spring la detectait au demarrage,
 * le bean Random deviendrait global et s'appliquerait a TOUS les services, pas seulement a MS2.
 * Elle n'est chargee que dans le contexte isole du client "MS2" cree par {@code @LoadBalancerClient}.
 */
public class Ms2RandomLoadBalancerConfig {

    @Bean
    public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                   LoadBalancerClientFactory factory) {
        String serviceId = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(
                factory.getLazyProvider(serviceId, ServiceInstanceListSupplier.class), serviceId);
    }
}
