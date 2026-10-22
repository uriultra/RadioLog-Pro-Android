import { CouncilMember } from '../types';

/**
 * Checks if a user profile represents Secretariat / Staff / Admin.
 * For now, Admin users represent the secretariat.
 * Future roles like 'בעל/ת תפקיד' or 'מזכירות' are automatically matched here.
 */
export function isSecretariatMember(m: CouncilMember): boolean {
  if (!m) return false;
  const roleLower = (m.role || '').toLowerCase();
  return Boolean(
    m.isAdmin ||
    roleLower.includes('admin') ||
    roleLower.includes('מזכיר') ||
    roleLower.includes('מנהל') ||
    roleLower.includes('בעל/ת תפקיד')
  );
}

/**
 * Checks if a user profile represents a regular council member.
 * Excludes administrators and secretariat/staff users.
 */
export function isRegularCouncilMember(m: CouncilMember): boolean {
  if (!m) return false;
  return !isSecretariatMember(m);
}
