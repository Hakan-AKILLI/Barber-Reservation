/**
 * Türkiye cep telefonu numarasını "05xxxxxxxxx" (11 hane) biçimine normalize eder.
 * Geçersizse null döner.
 */
export function normalizeTurkishPhone(raw: string): string | null {
  let digits = raw.replace(/\D/g, "");
  if (digits.length === 12 && digits.startsWith("90")) {
    digits = "0" + digits.substring(2);
  } else if (digits.length === 10 && digits.startsWith("5")) {
    digits = "0" + digits;
  }
  return /^05\d{9}$/.test(digits) ? digits : null;
}
