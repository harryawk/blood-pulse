package com.harryawk.pulse;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Scanner;
import org.bloodlang.ui.BloodView;
import org.json.JSONArray;
import org.json.JSONObject;

/** Finds a newer GitHub release, downloads it and hands it to Android's installer, which reports back here. */
public final class Updater extends BroadcastReceiver {
    private static final String LATEST = "https://api.github.com/repos/harryawk/blood-pulse/releases/latest";
    // Codes shown by Blood, see UPDATE_* in state.blood.
    private static final int NONE = 0, AVAILABLE = 1, INSTALLING = 2, FAILED = 3, PROGRESS = 100;

    private static BloodView view;
    private static int status = NONE;
    private static volatile JSONObject apk;

    /** Call on the main thread, before the view is attached. */
    static void attach(Activity activity, BloodView blood) {
        Context app = activity.getApplicationContext();
        view = blood;
        File state = stateFile(app);
        if (state.exists()) {
            try {
                blood.restoreState(Files.readAllBytes(state.toPath()));
            } catch (IOException e) {
                Log.w("Pulse", "Could not restore state after the update", e);
            }
            state.delete();
        }
        blood.onAppRequest(() -> new Thread(() -> install(app)).start());
        show(status);
        if (apk == null) new Thread(() -> check(app)).start();
    }

    private static File stateFile(Context app) {
        return new File(app.getNoBackupFilesDir(), "update-state");
    }

    private static void show(int code) {
        BloodView target = view;
        target.post(() -> {
            status = code;
            target.postEvent(code, null);
        });
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        return connection;
    }

    private static void check(Context app) {
        try (Scanner body = new Scanner(open(LATEST).getInputStream(), "UTF-8").useDelimiter("\\A")) {
            JSONObject release = new JSONObject(body.next());
            String installed = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName;
            if (!newer(release.getString("tag_name").substring(1), installed)) return;
            JSONArray assets = release.getJSONArray("assets");
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.getJSONObject(i);
                if (!asset.getString("name").endsWith("-arm64.apk")) continue;
                apk = asset;
                show(AVAILABLE);
                return;
            }
        } catch (Exception e) {
            Log.i("Pulse", "No update check: " + e);
        }
    }

    static boolean newer(String candidate, String installed) {
        String[] a = candidate.split("\\."), b = installed.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? Integer.parseInt(a[i]) : 0;
            int y = i < b.length ? Integer.parseInt(b[i]) : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    private static void install(Context app) {
        PackageInstaller installer = app.getPackageManager().getPackageInstaller();
        try {
            for (PackageInstaller.SessionInfo old : installer.getMySessions()) installer.abandonSession(old.getSessionId());
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(app.getPackageName());
            if (Build.VERSION.SDK_INT >= 31) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            }
            int id = installer.createSession(params);
            try (PackageInstaller.Session session = installer.openSession(id)) {
                download(session);
                show(INSTALLING);
                // Installing ends this process, so keep the counters for the new version's first start.
                byte[] state = view.saveState(1000);
                if (state != null) Files.write(stateFile(app).toPath(), state);
                int mutable = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
                session.commit(PendingIntent.getBroadcast(app, 0, new Intent(app, Updater.class),
                        PendingIntent.FLAG_UPDATE_CURRENT | mutable).getIntentSender());
            }
        } catch (Exception e) {
            Log.w("Pulse", "Update failed", e);
            stateFile(app).delete();
            show(FAILED);
        }
    }

    private static void download(PackageInstaller.Session session) throws Exception {
        long size = apk.getLong("size"), done = 0;
        int shown = 0;
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        try (InputStream in = open(apk.getString("browser_download_url")).getInputStream();
                OutputStream out = session.openWrite("pulse", 0, size)) {
            byte[] buffer = new byte[16384];
            for (int n; (n = in.read(buffer)) > 0 && (done += n) <= size; ) {
                sha.update(buffer, 0, n);
                out.write(buffer, 0, n);
                int percent = (int) (done * 99 / size);
                if (percent != shown) show(PROGRESS + (shown = percent));
            }
            session.fsync(out);
        }
        StringBuilder digest = new StringBuilder("sha256:");
        for (byte b : sha.digest()) digest.append(String.format("%02x", b));
        if (!digest.toString().equals(apk.getString("digest"))) throw new IOException("Download is damaged");
    }

    @Override public void onReceive(Context context, Intent result) {
        int code = result.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (code == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = result.getParcelableExtra(Intent.EXTRA_INTENT);
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            // Android does not always report a dismissed dialog, so leave the button usable behind it.
            if (view != null) show(AVAILABLE);
        } else if (code != PackageInstaller.STATUS_SUCCESS) {
            Log.w("Pulse", "Update not installed: " + result.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            stateFile(context).delete();
            if (view != null) show(code == PackageInstaller.STATUS_FAILURE_ABORTED ? AVAILABLE : FAILED);
        }
    }
}
