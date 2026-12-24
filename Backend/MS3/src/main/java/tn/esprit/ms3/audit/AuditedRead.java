package tn.esprit.ms3.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Lecture de donnees de sante a tracer dans le journal d'acces (voir HealthAccessAuditAspect).
 * La methode annotee doit avoir un parametre "userId" (String) ou "profileId"/"id" (Long, profil).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditedRead {

    /** Ce qui est consulte, en francais, ex. « Allergies ». */
    String value();
}
