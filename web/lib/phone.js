/**
 * Turns what a parent typed into one international form, so the same number
 * written three ways counts as one signup.
 *
 * Moroccan mobiles: 06XXXXXXXX, 07XXXXXXXX, +2126…, 002127…, 2126… → +212XXXXXXXXX
 * Anything else must already be international (+33…, 0033…), for parents abroad.
 * Returns null when the number cannot be a phone number.
 */
export function normalizePhone(input) {
  if (typeof input !== "string" || input.length > 64) return null;
  // Arabic-Indic digits are common on Arabic keyboards.
  const western = input.replace(/[٠-٩۰-۹]/g, (d) => String(d.charCodeAt(0) & 15));
  let digits = western.replace(/[\s().\u200e\u200f\u061c-]/g, "");
  if (digits.startsWith("00")) digits = "+" + digits.slice(2);

  const local = /^0([67]\d{8})$/.exec(digits);
  if (local) return "+212" + local[1];

  const bare = /^212([67]\d{8})$/.exec(digits);
  if (bare) return "+212" + bare[1];

  if (/^\+212/.test(digits)) return /^\+212[67]\d{8}$/.test(digits) ? digits : null;
  return /^\+[1-9]\d{7,14}$/.test(digits) ? digits : null;
}
