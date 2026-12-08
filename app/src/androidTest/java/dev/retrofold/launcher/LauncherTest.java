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
        android.view.MotionEvent cancel=android.view.MotionEvent.obtain(android.os.SystemClock.uptimeMillis(),android.os.SystemClock.uptimeMillis(),android.view.MotionEvent.ACTION_CANCEL,0,0,0);
        cancel.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        InstrumentationRegistry.getInstrumentation().getUiAutomation().injectInputEvent(cancel,true);cancel.recycle();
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
            onView(withId(R.id.stock_home)).check(matches(isDisplayed()));
            onView(withId(R.id.stock_dock)).check(matches(isDisplayed()));
            onView(withText("ROOM TO DO MORE")).check(doesNotExist());
            onView(withText("RETRO / FOLD")).check(doesNotExist());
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
                    .putString("mode",mode).putString("theme",theme).remove("favorites").remove("inner_layout").putInt("inner_page",0).commit();
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
                awaitCatalog(scenario);
                onView(withId("inner".equals(mode)?R.id.stock_home:R.id.mode_label)).check(matches(isDisplayed()));
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                InstrumentationRegistry.getInstrumentation().getUiAutomation().waitForIdle(150,5000);
                android.graphics.Bitmap screenshot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
                java.io.File file=new java.io.File(context.getExternalFilesDir(null),theme+"-"+mode+".png");
                try(java.io.FileOutputStream stream=new java.io.FileOutputStream(file)) {
                    screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream);
                }
                screenshot.recycle();
                if("inner".equals(mode)) {
                    onView(withId(R.id.drawer_button)).perform(click());
                    InstrumentationRegistry.getInstrumentation().getUiAutomation().waitForIdle(150,5000);
                    android.graphics.Bitmap drawer=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
                    try(java.io.FileOutputStream stream=new java.io.FileOutputStream(new java.io.File(context.getExternalFilesDir(null),theme+"-inner-drawer.png"))) {
                        drawer.compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream);
                    }
                    drawer.recycle();
                }
            }
        }
        context.getSharedPreferences("neonfold",Context.MODE_PRIVATE).edit().putString("mode","auto").putString("theme","neon").commit();
    }
    @Test public void innerHomeUsesNativeIconsAndSwipeUpDrawerDespiteRetroCoverTheme() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.getSharedPreferences("neonfold",Context.MODE_PRIVATE).edit()
                .putString("mode","inner").putString("theme","palm").putString("icons","pixel").commit();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            awaitCatalog(scenario);
            onView(withId(R.id.stock_dock)).check(matches(isDisplayed()));
            scenario.onActivity(activity -> {
                assertEquals(0,countPixelIcons(activity.findViewById(R.id.stock_home)));
                assertTrue(countImageIcons(activity.findViewById(R.id.stock_home))>0);
            });
            onView(withId(R.id.home_pages)).perform(swipeUp());
            onView(withId(R.id.stock_drawer)).check(matches(isDisplayed()));
            onView(withId(R.id.search_field)).perform(typeText("zzzzNoSuchApp999"),closeSoftKeyboard());
            onView(withText("No apps found")).check(matches(isDisplayed()));
            onView(withId(R.id.close_drawer)).perform(click());
            onView(withId(R.id.stock_home)).check(matches(isDisplayed()));
        }
    }
    @Test public void addingInnerShortcutDoesNotChangeCoverFavorites() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        android.content.SharedPreferences prefs=context.getSharedPreferences("neonfold",Context.MODE_PRIVATE);
        prefs.edit().putString("mode","inner").putString("favorites","cover-sentinel").remove("inner_layout").commit();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            awaitCatalog(scenario);
            java.util.concurrent.atomic.AtomicReference<String> label=new java.util.concurrent.atomic.AtomicReference<>();
            scenario.onActivity(activity -> label.set(AppCatalog.load(activity).get(0).label));
            onView(withId(R.id.drawer_button)).perform(click());
            onView(withId(R.id.search_field)).perform(typeText(label.get()),closeSoftKeyboard());
            onView(allOf(withText(label.get()),isDescendantOfA(withId(R.id.apps_grid)))).perform(longClick());
            onView(withText("Add to Home")).perform(click());
            onView(withId(R.id.stock_home)).check(matches(isDisplayed()));
            assertEquals("cover-sentinel",prefs.getString("favorites",""));
            scenario.recreate();awaitCatalog(scenario);
            scenario.onActivity(activity -> assertNotNull(activity.innerLayout().pages.get(0).cells[0]));
        }
    }
    @Test public void dragModelPersistsFoldersSwapsAndIndependentDock() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        android.content.SharedPreferences prefs=context.getSharedPreferences("home-layout-test",Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
        HomeLayout home=new HomeLayout(prefs);
        home.pages.get(0).cells[0]=HomeLayout.Item.app("first");
        home.pages.get(0).cells[1]=HomeLayout.Item.app("second");
        home.dock[0]=HomeLayout.Item.app("phone");
        home.move(false,0,0,false,0,1);
        assertNull(home.pages.get(0).cells[0]);
        assertEquals(java.util.Arrays.asList("second","first"),home.pages.get(0).cells[1].apps);
        assertTrue(home.pages.get(0).cells[1].folder());
        home.move(false,0,1,false,1,4);
        home.pages.get(0).cells[3]=HomeLayout.Item.app("camera");
        home.move(false,0,3,true,0,0);
        HomeLayout restored=new HomeLayout(prefs);
        assertEquals("camera",restored.dock[0].apps.get(0));
        assertEquals("phone",restored.pages.get(0).cells[3].apps.get(0));
        assertEquals(2,restored.pages.get(1).cells[4].apps.size());
    }
    @Test public void realAndroidWidgetCanBePlacedAndRestored() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        android.content.SharedPreferences prefs=context.getSharedPreferences("neonfold",Context.MODE_PRIVATE);
        prefs.edit().putString("mode","inner").remove("inner_layout").putInt("inner_page",0).commit();
        android.appwidget.AppWidgetProviderInfo provider=null;
        for(android.appwidget.AppWidgetProviderInfo candidate:android.appwidget.AppWidgetManager.getInstance(context).getInstalledProviders()) {
            if(candidate.configure==null && candidate.getProfile().equals(android.os.Process.myUserHandle()) && candidate.provider.getPackageName().equals("com.android.deskclock")){provider=candidate;break;}
        }
        assertNotNull("The test emulator must include a clock widget",provider);
        String label=provider.loadLabel(context.getPackageManager());
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            awaitCatalog(scenario);
            onView(allOf(withContentDescription("Empty home position 1"),isDisplayed())).perform(longClick());
            onView(withText("Widgets")).perform(click());
            onView(withText(label)).perform(click());
            long deadline=android.os.SystemClock.elapsedRealtime()+7000;
            while(android.os.SystemClock.elapsedRealtime()<deadline) {
                android.view.accessibility.AccessibilityNodeInfo root=InstrumentationRegistry.getInstrumentation().getUiAutomation().getRootInActiveWindow();
                if(root!=null && "com.android.settings".contentEquals(root.getPackageName())) {
                    java.util.List<android.view.accessibility.AccessibilityNodeInfo> allow=root.findAccessibilityNodeInfosByViewId("android:id/button1");
                    if(!allow.isEmpty())allow.get(0).performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
                }
                if(new HomeLayout(prefs).pages.get(0).widgetId>=0 && scenario.getState()==androidx.lifecycle.Lifecycle.State.RESUMED)break;
                android.os.SystemClock.sleep(100);
            }
            onView(withId(R.id.stock_home)).check(matches(isDisplayed()));
            scenario.onActivity(activity -> {
                assertTrue(activity.innerLayout().pages.get(0).widgetId>=0);
                assertTrue(countWidgetViews(activity.findViewById(R.id.stock_home))>0);
            });
            scenario.recreate();awaitCatalog(scenario);
            scenario.onActivity(activity -> assertTrue(countWidgetViews(activity.findViewById(R.id.stock_home))>0));
        } finally {
            HomeLayout saved=new HomeLayout(prefs);
            for(HomeLayout.Page page:saved.pages)if(page.widgetId>=0)new android.appwidget.AppWidgetHost(context,2002).deleteAppWidgetId(page.widgetId);
            prefs.edit().remove("inner_layout").commit();
        }
    }
    @Test public void holdingAndDraggingAnIconCreatesAnOpenableFolder() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        android.content.SharedPreferences prefs=context.getSharedPreferences("neonfold",Context.MODE_PRIVATE);
        ListFixture fixture=new ListFixture(context);
        prefs.edit().putString("mode","inner").remove("inner_layout").putInt("inner_page",0).commit();
        HomeLayout layout=new HomeLayout(prefs);
        layout.pages.get(0).cells[0]=HomeLayout.Item.app(fixture.first.key());
        layout.pages.get(0).cells[1]=HomeLayout.Item.app(fixture.second.key());layout.save();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            awaitCatalog(scenario);
            android.graphics.Rect start=new android.graphics.Rect(),end=new android.graphics.Rect();
            onView(withId(R.id.stock_home)).check(matches(isDisplayed()));
            scenario.onActivity(activity -> assertTrue(findDescription(activity.findViewById(R.id.stock_home),fixture.first.label).getGlobalVisibleRect(start)));
            android.util.Log.i("RetroFoldTest","Drag start "+start+" app="+fixture.first.label);
            long down=android.os.SystemClock.uptimeMillis();
            pointer(down,android.view.MotionEvent.ACTION_DOWN,start.centerX(),start.centerY());
            android.os.SystemClock.sleep(650);
            scenario.onActivity(activity -> assertTrue(findDescription(activity.findViewById(R.id.stock_home),fixture.second.label).getGlobalVisibleRect(end)));
            for(int step=1;step<=15;step++) {
                float fraction=step/15f;
                pointer(down,android.view.MotionEvent.ACTION_MOVE,start.centerX()+(end.centerX()-start.centerX())*fraction,start.centerY()+(end.centerY()-start.centerY())*fraction);
                android.os.SystemClock.sleep(16);
            }
            pointer(down,android.view.MotionEvent.ACTION_UP,end.centerX(),end.centerY());
            onView(withContentDescription("Folder")).perform(click());
            onView(withText(fixture.first.label)).check(matches(isDisplayed()));
            onView(withText(fixture.second.label)).check(matches(isDisplayed()));
        }
    }
    private static final class ListFixture {
        final AppCatalog.Entry first,second;
        ListFixture(Context context){java.util.List<AppCatalog.Entry> list=AppCatalog.load(context);first=list.get(0);second=list.get(1);}
    }
    private android.view.View findDescription(android.view.View view,String text) {
        if(text.contentEquals(view.getContentDescription()==null?"":view.getContentDescription()) && view.isShown())return view;
        if(view instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)view).getChildCount();i++) {
            android.view.View result=findDescription(((android.view.ViewGroup)view).getChildAt(i),text);if(result!=null)return result;
        }
        return null;
    }
    private void pointer(long down,int action,float x,float y) {
        android.view.MotionEvent event=android.view.MotionEvent.obtain(down,android.os.SystemClock.uptimeMillis(),action,x,y,0);
        event.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        // Native drag-and-drop creates a system-owned drag window; targeted app-only injection cannot cross it.
        assertTrue(InstrumentationRegistry.getInstrumentation().getUiAutomation().injectInputEvent(event,true));event.recycle();
    }
    private void shell(String command) throws Exception {
        try(android.os.ParcelFileDescriptor output=InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand(command);
            java.io.InputStream stream=new android.os.ParcelFileDescriptor.AutoCloseInputStream(output)) {
            while(stream.read()!=-1) {}
        }
    }
    private int countWidgetViews(android.view.View view) {
        int total=view instanceof android.appwidget.AppWidgetHostView?1:0;
        if(view instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)view).getChildCount();i++)total+=countWidgetViews(((android.view.ViewGroup)view).getChildAt(i));
        return total;
    }
    private int countPixelIcons(android.view.View view) {
        int total=view instanceof PixelIcon?1:0;
        if(view instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)view).getChildCount();i++)total+=countPixelIcons(((android.view.ViewGroup)view).getChildAt(i));
        return total;
    }
    private int countImageIcons(android.view.View view) {
        int total=view instanceof android.widget.ImageView?1:0;
        if(view instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)view).getChildCount();i++)total+=countImageIcons(((android.view.ViewGroup)view).getChildAt(i));
        return total;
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
