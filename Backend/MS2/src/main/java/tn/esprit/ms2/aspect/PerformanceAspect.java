package tn.esprit.ms2.aspect;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Spring AOP - @Around : mesure la duree de chaque methode des services et des taches planifiees.
 *
 * - Duree publiee dans Actuator : /actuator/metrics/wellnest.ms2.method.duration
 *   (filtrable : ?tag=class:MobilityAlertServiceImpl&tag=method:create) ;
 * - Avertissement dans le journal si la methode depasse wellnest.aop.slow-threshold-ms (500 ms).
 */
@Slf4j
@Aspect
@Component
public class PerformanceAspect {

    static final String METRIC = "wellnest.ms2.method.duration";

    private final ObjectProvider<MeterRegistry> meterRegistry;
    private final long slowThresholdMs;

    public PerformanceAspect(ObjectProvider<MeterRegistry> meterRegistry,
                             @Value("${wellnest.aop.slow-threshold-ms:500}") long slowThresholdMs) {
        this.meterRegistry = meterRegistry;
        this.slowThresholdMs = slowThresholdMs;
    }

    @Around("within(tn.esprit.ms2.service.impl..*) || within(tn.esprit.ms2.scheduler..*)")
    public Object measure(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.nanoTime();
        String outcome = "success";
        try {
            return joinPoint.proceed();
        } catch (Throwable error) {
            outcome = "error";
            throw error;
        } finally {
            long nanos = System.nanoTime() - start;
            String type = joinPoint.getSignature().getDeclaringType().getSimpleName();
            String method = joinPoint.getSignature().getName();
            MeterRegistry registry = meterRegistry.getIfAvailable();
            if (registry != null) {
                Timer.builder(METRIC)
                        .description("Duree des methodes des services de Physical Activity (Spring AOP)")
                        .tag("class", type)
                        .tag("method", method)
                        .tag("outcome", outcome)
                        .register(registry)
                        .record(java.time.Duration.ofNanos(nanos));
            }
            long ms = nanos / 1_000_000;
            if (ms >= slowThresholdMs) {
                log.warn("Methode lente : {}.{} a pris {} ms (seuil {} ms)", type, method, ms, slowThresholdMs);
            } else {
                log.debug("{}.{} : {} ms", type, method, ms);
            }
        }
    }
}
