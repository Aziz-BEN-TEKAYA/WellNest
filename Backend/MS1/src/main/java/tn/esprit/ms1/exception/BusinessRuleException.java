package tn.esprit.ms1.exception;

/** Regle metier non respectee (ex. date de fin avant la date de debut). */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) { super(message); }
}
