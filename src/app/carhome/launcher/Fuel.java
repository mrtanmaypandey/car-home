package app.carhome.launcher;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import org.json.JSONException;
import org.json.JSONObject;

/** What FuelLog says about the car. The last answer is kept, so the meter is there as soon as the screen is. */
final class Fuel {
    private final JSONObject o;

    private Fuel(JSONObject o) { this.o = o; }

    static Fuel saved(Context c) {
        try { return new Fuel(new JSONObject(Store.prefs(c).getString("fuel", "{}"))); } catch (JSONException e) { return new Fuel(new JSONObject()); }
    }

    /** Slow the first time, because FuelLog has to start: never call on the main thread. Null if FuelLog could not be asked. */
    static Fuel read(Context c) {
        try (Cursor q = c.getContentResolver().query(Uri.parse("content://" + Apps.FUEL + ".car/summary"), null, null, null, null)) {
            if (q == null) return null;
            JSONObject o = new JSONObject();
            if (q.moveToFirst()) {
                for (int i = 0; i < q.getColumnCount(); i++) {
                    if (q.isNull(i)) continue;
                    if (q.getType(i) == Cursor.FIELD_TYPE_STRING) o.put(q.getColumnName(i), q.getString(i)); else o.put(q.getColumnName(i), q.getDouble(i));
                }
            }
            Store.prefs(c).edit().putString("fuel", o.toString()).apply();
            return new Fuel(o);
        } catch (RuntimeException | JSONException e) {
            return null;
        }
    }

    static boolean installed(Context c) {
        try { c.getPackageManager().getPackageInfo(Apps.FUEL, 0); return true; } catch (android.content.pm.PackageManager.NameNotFoundException e) { return false; }
    }

    boolean has(String k) { return o.has(k); }
    double num(String k) { return o.optDouble(k); }
    long time(String k) { return (long) o.optDouble(k, 0); }
    String text(String k) { return o.optString(k, ""); }
    double kmpl() { return has("kmpl") ? num("kmpl") : 0; }
    double tank() { return has("tank_litres") && num("tank_litres") > 0 ? num("tank_litres") : 40; }

    /** Litres now: what FuelLog knew, less what the car has used since. NaN when nothing is logged yet. */
    double litres(double kmSince) {
        if (!has("litres_left")) return Double.NaN;
        return Math.max(0, num("litres_left") - (kmpl() > 0 ? kmSince / kmpl() : 0));
    }
}
