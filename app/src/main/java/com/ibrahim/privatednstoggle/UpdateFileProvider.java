package com.ibrahim.privatednstoggle;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/** Minimal provider serving only the downloaded update APK from cache.
 *  The file name is fixed and the canonical path is checked, so no
 *  other file can be reached through this provider. */
public class UpdateFileProvider extends ContentProvider {
    static final String APK_NAME = "PrivateDnsToggle.apk";

    private File file(Uri uri) throws FileNotFoundException {
        if (!APK_NAME.equals(uri.getLastPathSegment())) {
            throw new FileNotFoundException();
        }
        File dir = new File(getContext().getCacheDir(), "updates");
        File f = new File(dir, APK_NAME);
        try {
            if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath())) {
                throw new FileNotFoundException();
            }
        } catch (java.io.IOException e) {
            throw new FileNotFoundException();
        }
        return f;
    }

    @Override public boolean onCreate() { return true; }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        File f = file(uri);
        if (!f.exists()) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] proj, String sel,
                        String[] args, String sort) {
        MatrixCursor c = new MatrixCursor(
                new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        try {
            File f = file(uri);
            c.addRow(new Object[]{f.getName(), f.length()});
        } catch (FileNotFoundException ignored) {}
        return c;
    }

    @Override public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String sel, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String sel,
                                 String[] args) { return 0; }
}
