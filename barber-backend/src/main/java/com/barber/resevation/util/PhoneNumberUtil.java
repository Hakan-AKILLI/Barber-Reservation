package com.barber.resevation.util;

public final class PhoneNumberUtil {

    private PhoneNumberUtil() {
    }

    /**
     * Türkiye cep telefonu numarasını 11 haneli "05xxxxxxxxx" biçimine normalize eder.
     */
    public static String normalizeTurkishMobile(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            throw new IllegalArgumentException("Telefon numarası boş olamaz.");
        }

        String digits = rawPhone.replaceAll("\\D", "");
        if (digits.length() == 12 && digits.startsWith("90")) {
            digits = "0" + digits.substring(2);
        } else if (digits.length() == 10 && digits.startsWith("5")) {
            digits = "0" + digits;
        }

        if (!digits.matches("^05[0-9]{9}$")) {
            throw new IllegalArgumentException("Geçerli bir Türk cep telefonu giriniz (Örn: 05xxxxxxxxx).");
        }
        return digits;
    }
}
