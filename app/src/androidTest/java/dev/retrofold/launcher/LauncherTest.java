package dev.retrofold.launcher;

import android.content.Context;
import android.content.Intent;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.Before;
import org.junit.runner.RunWith;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.allOf;

@RunWith(AndroidJUnit4.class)
public class LauncherTest {
    @Before public void unlockTestEmulator() throws Exception {
        // Fresh CI emulators can boot behind the lock screen, hiding otherwise healthy activities.
        for(String command:new String[]{"input keyevent KEYCODE_WAKEUP","wm dismiss-keyguard"}) {
            try(android.os.ParcelFileDescriptor output=InstrumentationRegistry.getInstrumentation()
                    .getUiAutomation().executeShellCommand(command);
                java.io.InputStream stream=new android.os.ParcelFileDescriptor.AutoCloseInputStream(output)) {
                while(stream.read()!=-1) { /* Wait for the command to finish. */ }
            }
        }
    }
    @Test public void coverHomeOpensSearchAndReturnsHome() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.getSharedPreferences("neonfold",Context.MODE_PRIVATE).edit().putString("mode","outer").commit();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            awaitCatalog(scenario);
            onView(withId(R.id.mode_label)).check(matches(withText("A LITTLE LESS. A LITTLE BETTER.")));
            onView(withId(R.id.drawer_button)).perform(click());
            onView(withId(R.id.search_field)).perform(typeText("zzzzNoSuchApp999"),closeSoftKeyboard());
            onView(withText("No apps match your search.")).check(matches(isDisplayed()));
            onView(withId(R.id.close_drawer)).perform(click());
            onView(withId(R.id.drawer_button)).check(matches(isDisplayed()));
        }
    }
    @Test public void expandedHomeAndCatalogAreRealLauncherActivities() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.getSharedPreferences("neonfold",Context.MODE_PRIVATE).edit().putString("mode","inner").commit();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            awaitCatalog(scenario);
            onView(withId(R.id.mode_label)).check(matches(withText("ROOM TO DO MORE")));
            scenario.onActivity(activity -> {
                assertFalse(AppCatalog.load(activity).isEmpty());
                Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(context.getPackageName());
                assertNotNull(context.getPackageManager().resolveActivity(home,0));
            });
        }
    }
    @Test public void favoriteSelectionPersistsAfterRecreation() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.getSharedPreferences("neonfold",Context.MODE_PRIVATE).edit()
                .putString("mode","outer").putString("favorites","").commit();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            awaitCatalog(scenario);
            java.util.concurrent.atomic.AtomicReference<String> label=new java.util.concurrent.atomic.AtomicReference<>();
            scenario.onActivity(activity -> label.set(AppCatalog.load(activity).get(0).label));
            onView(withText("EDIT")).perform(click());
            onView(withId(R.id.search_field)).perform(typeText(label.get()),closeSoftKeyboard());
            onView(allOf(withText(label.get()),isDescendantOfA(withId(R.id.apps_grid)))).perform(click());
            onView(withId(R.id.close_drawer)).perform(click());
            scenario.recreate(); awaitCatalog(scenario);
            onView(withText(label.get())).check(matches(isDisplayed()));
            assertFalse(context.getSharedPreferences("neonfold",Context.MODE_PRIVATE).getString("favorites","").isEmpty());
        }
    }
    @Test public void coverPauseRequiresAnExplicitChoiceAfterCountdown() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.getSharedPreferences("neonfold",Context.MODE_PRIVATE).edit()
                .putString("mode","outer").putString("favorites","").putBoolean("pause",true).commit();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            awaitCatalog(scenario);
            java.util.concurrent.atomic.AtomicReference<String> label=new java.util.concurrent.atomic.AtomicReference<>();
            scenario.onActivity(activity -> label.set(AppCatalog.load(activity).get(0).label));
            onView(withId(R.id.drawer_button)).perform(click());
            onView(withId(R.id.search_field)).perform(typeText(label.get()),closeSoftKeyboard());
            onView(allOf(withText(label.get()),isDescendantOfA(withId(R.id.apps_grid)))).perform(click());
            onView(withText("A moment for intention")).check(matches(isDisplayed()));
            onView(withId(android.R.id.button1)).check(matches(not(isEnabled())));
            android.os.SystemClock.sleep(3300);
            onView(withText("Open app")).check(matches(isEnabled()));
            onView(withText("Stay here")).perform(click());
            onView(withId(R.id.search_field)).check(matches(isDisplayed()));
        }
    }
    @Test public void captureThemeAndModeScreenshots() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        for(String theme:new String[]{"neon","palm"}) for(String mode:new String[]{"outer","inner"}) {
            context.getSharedPreferences("neonfold",Context.MODE_PRIVATE).edit()
                    .putString("mode",mode).putString("theme",theme).remove("favorites").commit();
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
                awaitCatalog(scenario);
                onView(withId(R.id.mode_label)).check(matches(isDisplayed()));
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                InstrumentationRegistry.getInstrumentation().getUiAutomation().waitForIdle(150,5000);
                android.graphics.Bitmap screenshot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
                java.io.File file=new java.io.File(context.getExternalFilesDir(null),theme+"-"+mode+".png");
                try(java.io.FileOutputStream stream=new java.io.FileOutputStream(file)) {
                    screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream);
                }
                screenshot.recycle();
            }
        }
        context.getSharedPreferences("neonfold",Context.MODE_PRIVATE).edit().putString("mode","auto").putString("theme","neon").commit();
    }
    private void awaitCatalog(ActivityScenario<MainActivity> scenario) {
        java.util.concurrent.atomic.AtomicBoolean ready=new java.util.concurrent.atomic.AtomicBoolean();
        long deadline=android.os.SystemClock.elapsedRealtime()+10000;
        while(android.os.SystemClock.elapsedRealtime()<deadline) {
            scenario.onActivity(activity -> ready.set(activity.isCatalogReady()));
            if(ready.get()) return;
            android.os.SystemClock.sleep(50);
        }
        fail("App catalog did not load within 10 seconds");
    }
}
