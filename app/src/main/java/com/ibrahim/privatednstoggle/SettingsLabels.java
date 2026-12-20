package com.ibrahim.privatednstoggle;

import java.util.Locale;

/** Pure-Java multi-language Settings label matching (unit-testable).
 *  Languages: EN, UR, HI, AR, ZH (Hans/Hant), BN, FA, DE, ES, FR, PT,
 *  ID, TR, RU, JA, KO (search/entry).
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
        // ZH
        "关闭", "关", "關閉", "關",
        // BN
        "বন্ধ",
        // FA
        "خاموش",
        // DE
        "Aus",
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
        "自动", "自动（推荐）", "自動", "自動（建議）",
        "স্বয়ংক্রিয়", "স্বয়ংক্রিয়",
        "خودکار (پیشنهادی)",
        "Automatisch", "Automatisch (empfohlen)",
        "Automático", "Automático (recomendado)",
        "Automatique", "Automatique (recommandé)",
        "Otomatis", "Otomatis (direkomendasikan)",
        "Otomatik", "Otomatik (önerilen)",
        "Автоматически", "Автоматически (рекомендуется)", "Авто"
    };

    public static final String[] PROVIDER = {
        // EN (AOSP, Samsung, ColorOS, realme UI, OxygenOS, EMUI/MagicOS)
        "Private DNS provider hostname", "Private DNS Provider Hostname",
        "Designated Private DNS", "Designated private DNS",
        "Designated private DNS provider", "Specified Private DNS",
        "Specify private DNS provider", "Specified encrypted DNS service",
        "Configure Private DNS", "Provider hostname", "Specified DNS",
        "Private DNS hostname", "Custom DNS", "Custom private DNS",
        "Private DNS provider", "Private DNS provider name",
        "Hostname of the DNS provider",
        // UR
        "نجی DNS فراہم کنندہ کا ہوسٹ نام", "مقررہ نجی DNS",
        "فراہم کنندہ کا ہوسٹ نام", "پرائیویٹ DNS فراہم کنندہ کا ہوسٹ نام",
        // HI
        "निजी DNS प्रदाता होस्टनाम", "निर्दिष्ट निजी DNS", "प्रदाता होस्टनाम",
        // AR
        "اسم مضيف مزود DNS الخاص", "DNS الخاص المعيّن", "اسم مضيف المزود",
        // ZH
        "私人 DNS 提供商主机名", "指定 DNS", "指定私人 DNS",
        "私人 DNS 提供者主機名稱", "私人DNS提供商主机名", "指定加密 DNS 服务",
        // BN
        "প্রাইভেট DNS প্রদানকারীর হোস্টনাম", "নির্ধারিত প্রাইভেট DNS",
        // FA
        "نام میزبان ارائه‌دهنده DNS خصوصی", "DNS خصوصی تعیین‌شده",
        // DE
        "Hostname des privaten DNS-Anbieters", "Hostnamen des privaten DNS-Anbieters",
        // ES
        "Nombre de host del proveedor de DNS privado", "DNS privado designado",
        "Nombre de host del proveedor",
        // FR
        "Nom d'hôte du fournisseur DNS privé", "DNS privé désigné",
        "Nom d'hôte du fournisseur",
        // PT
        "Nome do host do provedor de DNS privado", "DNS privado designado",
        "Nome do host do provedor",
        // ID
        "Nama host penyedia DNS Pribadi", "DNS Pribadi yang ditentukan",
        "Nama host penyedia",
        // TR
        "Özel DNS sağlayıcı ana makine adı", "Belirlenen Özel DNS",
        "Sağlayıcı ana makine adı",
        // RU
        "Имя хоста поставщика частного DNS", "Указанный частный DNS",
        "Имя хоста поставщика", "Частный DNS-сервер"
    };

    public static final String[] SAVE = {
        "Save", "SAVE", "OK", "Done", "Apply", "Confirm",
        "محفوظ کریں", "ٹھیک ہے", "ہو گیا", "لاگو کریں", "تصدیق کریں",
        "सहेजें", "ठीक है", "हो गया", "लागू करें",
        "حفظ", "موافق", "تم", "تطبيق", "تأكيد",
        "保存", "确定", "应用", "确认", "儲存", "確定", "套用", "確認",
        "সংরক্ষণ", "সংরক্ষণ করুন", "ঠিক আছে",
        "ذخیره", "تایید",
        "Speichern", "Fertig", "Übernehmen",
        "Guardar", "Aceptar", "Listo", "Hecho", "Aplicar", "Confirmar",
        "Enregistrer", "Terminé", "Appliquer", "Confirmer",
        "Salvar", "Concluído", "Pronto", "Aplicar", "Confirmar",
        "Simpan", "Selesai", "Terapkan", "Konfirmasi",
        "Kaydet", "Tamam", "Bitti", "Uygula", "Onayla",
        "Сохранить", "ОК", "Готово", "Применить", "Подтвердить"
    };

    public static final String[] PRIVATE_DNS = {
        "Private DNS", "Configure Private DNS",
        "نجی DNS", "پرائیویٹ DNS",
        "निजी DNS",
        "DNS الخاص",
        "私人 DNS", "私人DNS", "加密 DNS",
        "প্রাইভেট DNS",
        "DNS خصوصی",
        "Privates DNS",
        "DNS privado",
        "DNS privé",
        "DNS Pribadi",
        "Özel DNS",
        "Частный DNS", "Приватный DNS",
        "プライベート DNS", "프라이빗 DNS"
    };

    public static final String[] NAV = {
        // EN (including singular "Other Connection" for Infinix HOT 50 Pro+
        // and "More connections" for Infinix HOT 10 XOS!)
        "Network & internet", "Network & Internet", "Connections",
        "More connections", "More connection settings", "More connection",
        "Connection & sharing", "Connection and sharing",
        "Connections and Sharing",
        "More connectivity options", "More connectivity",
        "Other wireless connections", "Other wireless connection",
        "Other connection settings", "Other Connection", "Other connections",
        "Other networks and connections", "Other networks & connections",
        "Other network & connections", "Other network and connections",
        "Wireless & networks", "Wireless and networks",
        "Network & connections", "Network and connections",
        "Wi-Fi & network", "SIM & Network Settings", "Hotspot & Connections",
        "Multi-Device Connection", "More settings", "More", "Advanced",
        "Connectivity", "Network",
        // UR
        "نیٹ ورک اور انٹرنیٹ", "کنکشنز", "مزید کنکشنز",
        "مزید کنکشن ترتیبات", "کنکشن اور شیئرنگ", "جدید ترتیبات",
        // HI
        "नेटवर्क और इंटरनेट", "कनेक्शन", "अधिक कनेक्शन",
        "कनेक्शन और साझाकरण", "उन्नत",
        // AR
        "الشبكة والإنترنت", "الاتصالات", "المزيد من الاتصالات",
        "الاتصال والمشاركة", "خيارات اتصال أخرى", "متقدم",
        // ZH
        "网络和互联网", "连接", "更多连接", "更多连接设置",
        "连接与共享", "其他无线连接", "高級", "高级", "更多連線設定", "連線與共用",
        // BN
        "নেটওয়ার্ক ও ইন্টারনেট", "সংযোগ", "আরও সংযোগ", "উন্নত",
        // FA
        "شبکه و اینترنت", "اتصالات", "اتصالات بیشتر", "پیشرفته",
        // DE
        "Netzwerk & Internet", "Verbindungen", "Weitere Verbindungseinstellungen",
        "Weitere Verbindungen", "Erweitert",
        // ES
        "Red e Internet", "Conexiones", "Más conexiones",
        "Conexión y uso compartido", "Más opciones de conectividad", "Avanzado",
        // FR
        "Réseau et Internet", "Connexions", "Plus de connexions",
        "Connexion et partage", "Plus d'options de connectivité", "Avancé",
        // PT
        "Rede e Internet", "Conexões", "Mais conexões",
        "Conexão e compartilhamento", "Mais opções de conectividade", "Avançado",
        // ID
        "Jaringan & internet", "Koneksi", "Koneksi lainnya",
        "Koneksi & berbagi", "Opsi konektivitas lainnya", "Lanjutan",
        // TR
        "Ağ ve internet", "Bağlantılar", "Diğer bağlantılar",
        "Bağlantı ve paylaşım", "Diğer bağlantı seçenekleri", "Gelişmiş",
        // RU
        "Сеть и интернет", "Подключения", "Другие подключения",
        "Подключение и общий доступ", "Дополнительные параметры подключения",
        "Дополнительно", "Расширенные настройки"
    };

    /** Words matching the Settings app search button/box across languages. */
    public static final String[] SEARCH_LABELS = {
        "Search settings", "Search Settings", "Search",
        "ترتیبات تلاش کریں", "تلاش کریں", "تلاش",
        "بحث في الإعدادات", "بحث",
        "सेटिंग खोजें", "खोजें",
        "搜索设置", "搜索", "搜尋設定", "搜尋",
        "Einstellungen durchsuchen", "Suchen",
        "Buscar ajustes", "Buscar",
        "Rechercher dans les paramètres", "Rechercher",
        "Pesquisar configurações", "Pesquisar",
        "Cari setelan", "Cari",
        "Ayarlarda ara", "Ara",
        "Поиск в настройках", "Поиск"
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

    public static boolean isSearchTriggerText(String text) {
        if (text == null) return false;
        String n = normalize(text);
        if (n.isEmpty()) return false;
        for (String label : SEARCH_LABELS) {
            if (n.equals(normalize(label))) return true;
        }
        return n.startsWith("search ") || n.startsWith("ترتیبات")
                || n.contains("search settings");
    }

    /** A "Private DNS" settings row: exact label, or label followed by a
     *  summary separator (":", "·", "-", "—", "(", ",", newline) or a known
     *  status value/hostname after a space. Never matches the 3rd option label. */
    public static boolean isPrivateDnsRow(String text) {
        if (text == null) return false;
        if (matches(text, Category.PROVIDER)) return false;
        if (matches(text, Category.PRIVATE_DNS)) return true;
        String raw = text.trim();
        String n = normalize(raw);
        for (String label : PRIVATE_DNS) {
            String l = normalize(label);
            if (n.startsWith(l) && n.length() > l.length()) {
                String rest = n.substring(l.length());
                if (rest.startsWith(":") || rest.startsWith("·")
                        || rest.startsWith("-") || rest.startsWith("—")
                        || rest.startsWith("–") || rest.startsWith("(")
                        || rest.startsWith(",")) {
                    return true;
                }
                if (rest.startsWith(" ") || rest.startsWith("\u00a0")) {
                    String tail = rest.trim();
                    if (matches(tail, Category.OFF)
                            || matches(tail, Category.AUTOMATIC)
                            || DnsProfiles.isValidHostname(tail)
                            || raw.contains("\n")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Classify a view-id resource name (e.g. "com.android.settings:id/..."). */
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
        if (id.equals("button1")
                || ((id.contains("save") || id.contains("confirm"))
                    && !id.contains("saver") && !id.contains("power_save"))) {
            return Category.SAVE;
        }
        if (id.contains("network") || id.contains("connection")
                || id.contains("connectivity")) return Category.NAV;
        return null;
    }

    public static boolean isSearchViewId(String viewId) {
        if (viewId == null) return false;
        String id = viewId.toLowerCase(Locale.ROOT);
        int slash = id.lastIndexOf('/');
        if (slash >= 0) id = id.substring(slash + 1);
        return id.contains("search_action_bar")
                || id.contains("search_bar")
                || id.contains("search_src_text")
                || id.contains("search_edit")
                || id.contains("search_button")
                || id.contains("search_mag_icon")
                || id.contains("open_search_view_edit_text")
                || id.contains("search_view")
                || id.contains("search_plate")
                || id.contains("search_box")
                || id.contains("settings_search")
                || id.contains("action_search")
                || id.contains("search_input")
                || id.equals("menu_search")
                || id.equals("search");
    }
}
