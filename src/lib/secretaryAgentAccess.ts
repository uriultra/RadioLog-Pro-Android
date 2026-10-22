import { CouncilMember } from '../types';

/**
 * Specifically authorized project administrator email for the Digital Secretary Agent.
 * This ensures the private assistant is restricted strictly to the designated administrator.
 */
export const AUTHORIZED_SECRETARY_AGENT_EMAIL = 'mikamanor@gmail.com';

/**
 * Determines whether the current authenticated user is authorized to access
 * the Digital Secretary Agent ("סגן/ית המזכ״ל" / "مساعد/ة الأمين العام").
 *
 * Rules:
 * - User must be logged in.
 * - User must be the designated authorized project administrator (mikamanor@gmail.com).
 * - Regular council members and non-authorized users are strictly denied.
 */
export function canAccessSecretaryAgent(user: CouncilMember | null | undefined): boolean {
  if (!user || !user.email) {
    return false;
  }
  const emailNormalized = user.email.trim().toLowerCase();
  return emailNormalized === AUTHORIZED_SECRETARY_AGENT_EMAIL.toLowerCase();
}
