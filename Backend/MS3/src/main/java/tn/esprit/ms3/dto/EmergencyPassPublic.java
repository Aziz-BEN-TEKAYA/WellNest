package tn.esprit.ms3.dto;

import tn.esprit.ms3.entity.EmergencyPass;

/** Ce que voit la personne qui scanne le QR code : ni id, ni profil, ni jeton. */
public record EmergencyPassPublic(String bloodType, String allergies, String treatments,
                                  String emergencyContactName, String emergencyContactPhone) {

    public static EmergencyPassPublic of(EmergencyPass p) {
        return new EmergencyPassPublic(p.getBloodType(), p.getAllergies(), p.getTreatments(),
                p.getEmergencyContactName(), p.getEmergencyContactPhone());
    }
}
