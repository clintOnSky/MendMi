package app.mendme;

import android.Manifest;
import android.content.ContentProviderOperation;
import android.content.ContentProviderResult;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.provider.ContactsContract.Data;
import android.provider.ContactsContract;
import android.provider.ContactsContract.RawContacts;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A watch only receives a number, then asks the phone whose it is. One contact holds our placeholder number and
 * is renamed for each call, for example "Ada · WhatsApp". No other contact is ever read or changed.
 */
final class CallerCard {
    static final String IDLE = "MendMi (don't call)";
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED
                && c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    static void set(Context c, String name, Runnable then) {
        WORK.execute(() -> {
            if (allowed(c)) try {
                write(c, name);
            } catch (Exception e) {
                Events.add(c, "Couldn't update the caller name: " + e.getClass().getSimpleName());
            }
            if (then != null) Bridge.MAIN.post(then);
        });
    }

    /** Deletes the contact we made, if it is still ours. */
    static void remove(Context c) {
        WORK.execute(() -> {
            if (allowed(c)) try {
                long raw = find(c);
                if (raw >= 0) c.getContentResolver().delete(ContentUris.withAppendedId(RawContacts.CONTENT_URI, raw), null, null);
                Events.prefs(c).edit().remove("card").apply();
            } catch (Exception e) {
                Events.add(c, "Couldn't remove the MendMi contact: " + e.getClass().getSimpleName());
            }
        });
    }

    private static void write(Context c, String name) throws Exception {
        long raw = find(c);
        ArrayList<ContentProviderOperation> ops = new ArrayList<>();
        if (raw < 0) {
            ops.add(ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                    .withValue(RawContacts.ACCOUNT_TYPE, null).withValue(RawContacts.ACCOUNT_NAME, null)
                    .withValue(RawContacts.AGGREGATION_MODE, RawContacts.AGGREGATION_MODE_DISABLED).build());
            ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, 0)
                    .withValue(Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE).withValue(Phone.NUMBER, Bridge.NUMBER)
                    .withValue(Phone.TYPE, Phone.TYPE_OTHER).build());
            ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, 0)
                    .withValue(Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(StructuredName.GIVEN_NAME, name).build());
        } else {
            ops.add(ContentProviderOperation.newUpdate(Data.CONTENT_URI)
                    .withSelection(Data.RAW_CONTACT_ID + "=? AND " + Data.MIMETYPE + "=?",
                            new String[]{String.valueOf(raw), StructuredName.CONTENT_ITEM_TYPE})
                    .withValue(StructuredName.GIVEN_NAME, name).withValue(StructuredName.FAMILY_NAME, null).build());
        }
        ContentProviderResult[] r = c.getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
        if (raw < 0) Events.prefs(c).edit().putLong("card", ContentUris.parseId(r[0].uri)).apply();
    }

    /** Only the contact we made ourselves, and only while it still holds our number. */
    private static long find(Context c) {
        long raw = Events.prefs(c).getLong("card", -1);
        if (raw < 0) return -1;
        try (Cursor q = c.getContentResolver().query(Data.CONTENT_URI, new String[]{Data.RAW_CONTACT_ID},
                Data.RAW_CONTACT_ID + "=? AND " + Data.MIMETYPE + "=? AND " + Phone.NUMBER + "=?",
                new String[]{String.valueOf(raw), Phone.CONTENT_ITEM_TYPE, Bridge.NUMBER}, null)) {
            return q != null && q.moveToFirst() ? raw : -1;
        }
    }
}
