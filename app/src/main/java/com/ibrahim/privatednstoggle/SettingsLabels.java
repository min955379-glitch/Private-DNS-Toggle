package com.ibrahim.privatednstoggle;

import java.util.Locale;

/** Pure-Java multi-language Settings label matching (unit-testable).
 *  Languages: EN, UR, HI, AR, ES, FR, PT, ID, TR, RU.
 *  Matching is exact after normalisation (trim, collapse whitespace,
 *  case-fold), so a row is never tapped on a loose substring guess. */
public final class SettingsLabels {
    private SettingsLabels() {}

    public enum Category { OFF, AUTOMATIC, PROVIDER, SAVE, PRIVATE_DNS, NAV }

    public static final String[] OFF = {
        // EN
        "Off",
        // UR
        "بند", "آف",
        // HI
        "बंद",
        // AR
        "إيقاف", "متوقف", "إيقاف التشغيل",
        // ES
        "Desactivado", "Apagado",
        // FR
        "Désactivé", "Arrêt",
        // PT
        "Desativado", "Desligado",
        // ID
        "Mati", "Nonaktif",
        // TR
        "Kapalı",
        // RU
        "Выкл.", "Выключено", "Отключено"
    };

    public static final String[] AUTOMATIC = {
        "Automatic", "Automatic (recommended)", "Auto",
        "خودکار", "خودکار (تجویز کردہ)",
        "स्वचालित", "स्वचालित (अनुशंसित)",
        "تلقائي", "تلقائي (موصى به)",
        "Automático", "Automático (recomendado)",
        "Automatique", "Automatique (recommandé)",
        "Automático", "Automático (recomendado)",
        "Otomatis", "Otomatis (direkomendasikan)",
        "Otomatik", "Otomatik (önerilen)",
        "Автоматически", "Автоматически (рекомендуется)", "Авто"
    };

    public static final String[] PROVIDER = {
        "Private DNS provider hostname", "Private DNS Provider Hostname",
        "Designated Private DNS", "Provider hostname", "Specified DNS",
        "Private DNS hostname", "Custom DNS", "Private DNS provider",
        "نجی DNS فراہم کنندہ کا ہوسٹ نام", "مقررہ نجی DNS",
        "فراہم کنندہ کا ہوسٹ نام", "پرائیویٹ DNS فراہم کنندہ کا ہوسٹ نام",
        "निजी DNS प्रदाता होस्टनाम", "निर्दिष्ट निजी DNS", "प्रदाता होस्टनाम",
        "اسم مضيف مزود DNS الخاص", "DNS الخاص المعيّن", "اسم مضيف المزود",
        "Nombre de host del proveedor de DNS privado", "DNS privado designado",
        "Nombre de host del proveedor",
        "Nom d'hôte du fournisseur DNS privé", "DNS privé désigné",
        "Nom d'hôte du fournisseur",
        "Nome do host do provedor de DNS privado", "DNS privado designado",
        "Nome do host do provedor",
        "Nama host penyedia DNS Pribadi", "DNS Pribadi yang ditentukan",
        "Nama host penyedia",
        "Özel DNS sağlayıcı ana makine adı", "Belirlenen Özel DNS",
        "Sağlayıcı ana makine adı",
        "Имя хоста поставщика частного DNS", "Указанный частный DNS",
        "Имя хоста поставщика", "Частный DNS-сервер"
    };

    public static final String[] SAVE = {
        "Save", "SAVE", "OK", "Done",
        "محفوظ کریں", "ٹھیک ہے", "ہو گیا",
        "सहेजें", "ठीक है", "हो गया",
        "حفظ", "موافق", "تم",
        "Guardar", "Aceptar", "Listo", "Hecho",
        "Enregistrer", "Terminé",
        "Salvar", "Guardar", "Concluído", "Pronto",
        "Simpan", "Selesai",
        "Kaydet", "Tamam", "Bitti",
        "Сохранить", "ОК", "Готово"
    };

    public static final String[] PRIVATE_DNS = {
        "Private DNS",
        "نجی DNS", "پرائیویٹ DNS",
        "निजी DNS",
        "DNS الخاص",
        "DNS privado",
        "DNS privé",
        "DNS privado",
        "DNS Pribadi",
        "Özel DNS",
        "Частный DNS", "Приватный DNS"
    };

    public static final String[] NAV = {
        "Network & internet", "Network & Internet", "Connections",
        "More connections", "More connection settings",
        "Connection & sharing", "More connectivity options",
        "Other wireless connections", "Other connection settings",
        "Wi-Fi & network", "SIM & Network Settings", "Advanced",
        "Hotspot & Connections", "Multi-Device Connection",
        "نیٹ ورک اور انٹرنیٹ", "کنکشنز", "مزید کنکشنز",
        "کنکشن اور شیئرنگ", "جدید ترتیبات",
        "नेटवर्क और इंटरनेट", "कनेक्शन", "अधिक कनेक्शन",
        "कनेक्शन और साझाकरण", "उन्नत",
        "الشبكة والإنترنت", "الاتصالات", "المزيد من الاتصالات",
        "الاتصال والمشاركة", "خيارات اتصال أخرى", "متقدم",
        "Red e Internet", "Conexiones", "Más conexiones",
        "Conexión y uso compartido", "Más opciones de conectividad", "Avanzado",
        "Réseau et Internet", "Connexions", "Plus de connexions",
        "Connexion et partage", "Plus d'options de connectivité", "Avancé",
        "Rede e Internet", "Conexões", "Mais conexões",
        "Conexão e compartilhamento", "Mais opções de conectividade", "Avançado",
        "Jaringan & internet", "Koneksi", "Koneksi lainnya",
        "Koneksi & berbagi", "Opsi konektivitas lainnya", "Lanjutan",
        "Ağ ve internet", "Bağlantılar", "Diğer bağlantılar",
        "Bağlantı ve paylaşım", "Diğer bağlantı seçenekleri", "Gelişmiş",
        "Сеть и интернет", "Подключения", "Другие подключения",
        "Подключение и общий доступ", "Дополнительные параметры подключения",
        "Дополнительно", "Расширенные настройки"
    };

    public static String[] labels(Category c) {
        switch (c) {
            case OFF: return OFF;
            case AUTOMATIC: return AUTOMATIC;
            case PROVIDER: return PROVIDER;
            case SAVE: return SAVE;
            case PRIVATE_DNS: return PRIVATE_DNS;
            default: return NAV;
        }
    }

    public static String normalize(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /** Exact (normalised) match of a node text/description against a category. */
    public static boolean matches(String text, Category c) {
        if (text == null) return false;
        String n = normalize(text);
        if (n.isEmpty()) return false;
        for (String label : labels(c)) {
            if (n.equals(normalize(label))) return true;
        }
        return false;
    }

    /** A "Private DNS" settings row: exact label, or a label that starts
     *  with it (summary appended) but is not the provider-hostname option. */
    public static boolean isPrivateDnsRow(String text) {
        if (text == null) return false;
        if (matches(text, Category.PROVIDER)) return false;
        if (matches(text, Category.PRIVATE_DNS)) return true;
        String n = normalize(text);
        for (String label : PRIVATE_DNS) {
            String l = normalize(label);
            if (n.startsWith(l) && n.length() > l.length()) {
                String rest = n.substring(l.length());
                // Summary separators only: "Private DNS: Off", "Private DNS · ..."
                if (rest.startsWith(":") || rest.startsWith("·")
                        || rest.startsWith("-") || rest.startsWith("—")
                        || rest.startsWith("(")) return true;
            }
        }
        return false;
    }

    /** Classify a view-id resource name (e.g. "com.android.settings:id/...").
     *  Returns the category the id suggests, or null. Structure/id matching
     *  complements label matching on OEM screens. */
    public static Category classifyViewId(String viewId) {
        if (viewId == null) return null;
        String id = viewId.toLowerCase(Locale.ROOT);
        int slash = id.lastIndexOf('/');
        if (slash >= 0) id = id.substring(slash + 1);
        if (id.contains("private_dns") || id.contains("privatedns")) {
            if (id.contains("off")) return Category.OFF;
            if (id.contains("automatic") || id.contains("opportunistic")
                    || id.contains("auto")) return Category.AUTOMATIC;
            if (id.contains("hostname") || id.contains("provider")
                    || id.contains("designated") || id.contains("custom")) {
                return Category.PROVIDER;
            }
            return Category.PRIVATE_DNS;
        }
        if (id.equals("button1") || id.contains("save") || id.contains("confirm")) {
            return Category.SAVE;
        }
        if (id.contains("network") || id.contains("connection")
                || id.contains("connectivity")) return Category.NAV;
        return null;
    }
}
