package demo.focusreader;

/** Разбор ответов ELM327 (CAN, заголовки выключены). */
final class Obd {
    /** Собирает байты ответа в одну hex-строку, убирая номера кадров и длину. */
    static String payload(String raw) {
        StringBuilder out = new StringBuilder();
        for (String line : raw.split("[\r\n]+")) {
            String s = line.trim();
            int colon = s.indexOf(':');
            if (colon >= 0) s = s.substring(colon + 1);
            s = s.replace(" ", "");
            if (s.length() % 2 == 0 && s.matches("[0-9A-Fa-f]+")) out.append(s.toUpperCase());
        }
        return out.toString();
    }

    static String vin(String raw) {
        String p = payload(raw);
        int i = p.indexOf("4902");
        if (i < 0 || p.length() < i + 6 + 34) return "не прочитан";
        StringBuilder v = new StringBuilder();
        for (int k = i + 6; k < i + 6 + 34; k += 2)
            v.append((char) Integer.parseInt(p.substring(k, k + 2), 16));
        return v.toString();
    }

    static String dtc(String raw) {
        String p = payload(raw);
        if (!p.startsWith("43") || p.length() < 4) return "нет ответа: " + raw.trim();
        int n = Integer.parseInt(p.substring(2, 4), 16);
        if (n == 0) return "ошибок нет";
        if (p.length() < 4 + n * 4) return "неполный ответ: " + raw.trim();
        StringBuilder r = new StringBuilder();
        for (int k = 0; k < n; k++) {
            int c = Integer.parseInt(p.substring(4 + k * 4, 8 + k * 4), 16);
            r.append("PCBU".charAt(c >> 14))
             .append((c >> 12) & 3)
             .append(String.format("%03X ", c & 0xFFF));
        }
        return r.toString().trim();
    }
}
