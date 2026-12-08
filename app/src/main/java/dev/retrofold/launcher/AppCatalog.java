package dev.retrofold.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.drawable.Drawable;
import android.os.Process;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class AppCatalog {
    static final class Entry {
        final ComponentName component;
        final String label;
        final LauncherActivityInfo activity;
        Entry(LauncherActivityInfo activity) {
            this.activity = activity;
            component = activity.getComponentName();
            label = activity.getLabel().toString();
        }
        String key() { return component.flattenToString(); }
        Drawable icon() { return activity.getBadgedIcon(0); }
    }
    static List<Entry> load(Context context) {
        List<Entry> result = new ArrayList<>();
        LauncherApps launcher = context.getSystemService(LauncherApps.class);
        for (LauncherActivityInfo info : launcher.getActivityList(null, Process.myUserHandle())) {
            if (!info.getComponentName().getPackageName().equals(context.getPackageName())) {
                result.add(new Entry(info));
            }
        }
        Collator collator = Collator.getInstance();
        result.sort((a,b) -> collator.compare(a.label, b.label));
        return result;
    }
    static List<Entry> filter(List<Entry> apps, String query) {
        String term = query.trim().toLowerCase(Locale.ROOT);
        List<Entry> result = new ArrayList<>();
        for (Entry app : apps) {
            if (app.label.toLowerCase(Locale.ROOT).contains(term)) result.add(app);
        }
        return result;
    }
    static void launch(Context context, Entry app) {
        context.getSystemService(LauncherApps.class).startMainActivity(
                app.component, Process.myUserHandle(), null, null);
    }
}
