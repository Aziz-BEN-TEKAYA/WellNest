package tn.esprit.ms2.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Propagation du token : quand MS2 appelle un autre microservice (Feign), il transmet le JWT
 * de l'utilisateur qui l'a appele. Le microservice appele sait ainsi QUI demande et avec quels roles.
 * (Necessite spring.cloud.circuitbreaker.resilience4j.disable-thread-pool=true : l'appel Feign
 * reste dans le thread de la requete HTTP, ou se trouve le token.)
 */
@Component
public class TokenRelayInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String authorization = attributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
            if (authorization != null && !template.headers().containsKey(HttpHeaders.AUTHORIZATION)) {
                template.header(HttpHeaders.AUTHORIZATION, authorization);
            }
        }
    }
}
