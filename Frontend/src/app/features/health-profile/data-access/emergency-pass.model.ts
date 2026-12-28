/** Passeport d'urgence tel que le voit son proprietaire (GET/PUT /profiles/{id}/emergency-pass). */
export interface EmergencyPass {
  id?: number;
  profileId: number;
  shareToken?: string;
  bloodType?: string | null;
  allergies?: string | null;
  treatments?: string | null;
  emergencyContactName?: string | null;
  emergencyContactPhone?: string | null;
  active: boolean;
  expiresAt?: string | null;
  updatedAt?: string;
}

/** Ce que le/la retraite(e) envoie : jamais le jeton ni le profil (fixes par MS3). */
export interface EmergencyPassInput {
  bloodType: string | null;
  allergies: string | null;
  treatments: string | null;
  emergencyContactName: string | null;
  emergencyContactPhone: string | null;
  active: boolean;
  expiresAt: string | null;
}

/** Ce que renvoie le lien public du QR code (GET /emergency-pass/{token}). */
export interface EmergencyPassPublic {
  bloodType: string | null;
  allergies: string | null;
  treatments: string | null;
  emergencyContactName: string | null;
  emergencyContactPhone: string | null;
}
