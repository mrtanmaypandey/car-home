package app.carhome.launcher;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Pictures and sounds on the display and on a USB stick, for displays that have no app for choosing files. */
final class Files {
    private Files() {}

    /** The newest first. Each one's id is its address. Slow: not for the main thread. */
    static List<Apps.App> list(Context c, boolean pictures) {
        List<Apps.App> out = new ArrayList<>();
        Uri all = pictures ? MediaStore.Images.Media.EXTERNAL_CONTENT_URI : MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        ContentResolver r = c.getContentResolver();
        try (Cursor q = r.query(all, new String[] {"_id", "_display_name"}, null, null, "date_modified DESC")) {
            while (q != null && q.moveToNext() && out.size() < 60) {
                Apps.App a = new Apps.App();
                a.id = ContentUris.withAppendedId(all, q.getLong(0)).toString();
                a.name = String.valueOf(q.getString(1));
                a.icon = R.drawable.ic_music;
                if (pictures) {
                    Bitmap b = small(r, Uri.parse(a.id));
                    if (b == null) continue;
                    a.own = new BitmapDrawable(c.getResources(), b);
                }
                out.add(a);
            }
        } catch (RuntimeException e) { /* Not allowed, or no storage. */ }
        return out;
    }

    private static Bitmap small(ContentResolver r, Uri u) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = r.openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); } catch (IOException | RuntimeException e) { return null; }
        if (o.outWidth <= 0) return null;
        o.inJustDecodeBounds = false;
        for (o.inSampleSize = 1; Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 220; ) o.inSampleSize *= 2;
        try (InputStream in = r.openInputStream(u)) { return BitmapFactory.decodeStream(in, null, o); } catch (IOException | RuntimeException e) { return null; }
    }
}
