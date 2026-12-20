package com.ibrahim.privatednstoggle;

import android.content.Context;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Loads and caches assets/phone_settings_map.json for the current device. */
public final class PhoneBrandStore {
    private PhoneBrandStore() {}

    private static volatile PhoneBrandMap cached;

    public static PhoneBrandMap get(Context c) {
        PhoneBrandMap m = cached;
        if (m != null) return m;
        synchronized (PhoneBrandStore.class) {
            if (cached != null) return cached;
            try (InputStream in = c.getAssets().open(PhoneBrandMap.ASSET_NAME);
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                String json = new String(out.toByteArray(), StandardCharsets.UTF_8);
                cached = PhoneBrandMap.parse(json);
            } catch (Exception e) {
                cached = PhoneBrandMap.fallback();
            }
            return cached;
        }
    }

    public static PhoneBrandMap.BrandProfile currentBrand(Context c) {
        return get(c).match(Build.MANUFACTURER, Build.BRAND);
    }

    public static String deviceSummary() {
        String manu = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        String model = Build.MODEL == null ? "" : Build.MODEL.trim();
        if (model.toLowerCase(java.util.Locale.ROOT)
                .startsWith(manu.toLowerCase(java.util.Locale.ROOT))) {
            return model;
        }
        return (manu + " " + model).trim();
    }
}
