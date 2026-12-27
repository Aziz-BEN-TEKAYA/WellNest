package tn.esprit.apigateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import static org.assertj.core.api.Assertions.assertThat;

/** X-User-Id transmis aux microservices : le sub du token, ou le senior demande par un aidant. */
class UserHeadersFilterTest {

    private static MockServerWebExchange request(String requestedUser) {
        MockServerHttpRequest.BaseBuilder<?> r = MockServerHttpRequest.get("/api/v1/sleep-wellness/mood-entries");
        if (requestedUser != null) r.header(UserHeadersFilter.USER_ID, requestedUser);
        return MockServerWebExchange.from(r);
    }

    @Test
    void unSeniorNePeutPasChoisirUnAutreSenior() {
        assertThat(UserHeadersFilter.targetUser(request("fatima"), "voisin", "RETIREE")).isEqualTo("voisin");
    }

    @Test
    void lAidantConsulteLeSeniorDemande() {
        assertThat(UserHeadersFilter.targetUser(request("fatima"), "karim", "CAREGIVER")).isEqualTo("fatima");
        assertThat(UserHeadersFilter.targetUser(request("fatima"), "admin", "ADMIN")).isEqualTo("fatima");
    }

    @Test
    void sansSeniorDemandeCestLeSubDuToken() {
        assertThat(UserHeadersFilter.targetUser(request(null), "karim", "CAREGIVER")).isEqualTo("karim");
    }
}
