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
