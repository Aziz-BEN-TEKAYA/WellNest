package tn.esprit.ms5.event;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.test.context.ActiveProfiles;

/** MS5 doit demarrer meme sans Kafka. Cela ne garantit pas la reception des evenements. */
class KafkaStartupTests {

    @Nested
    @SpringBootTest(properties = {
            "spring.kafka.listener.auto-startup=true",
            "spring.kafka.bootstrap-servers=localhost:1",
            "spring.datasource.url=jdbc:h2:mem:kafka_down;DB_CLOSE_DELAY=-1"
    })
    @ActiveProfiles("dev")
    class BrokerUnavailable {

        @Autowired KafkaListenerEndpointRegistry registry;

        @Test
        void applicationStarts() {
            assertThat(registry.getListenerContainers()).isNotEmpty();
        }
    }

    @Nested
    @SpringBootTest(properties = {
            "wellnest.kafka.enabled=false",
            "spring.datasource.url=jdbc:h2:mem:kafka_off;DB_CLOSE_DELAY=-1"
    })
    @ActiveProfiles("dev")
    class KafkaDisabled {

        @Autowired ApplicationContext context;

        @Test
        void noListenerIsCreated() {
            assertThat(context.getBeansOfType(MobilityAlertListener.class)).isEmpty();
        }
    }
}
