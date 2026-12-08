package dev.retrofold.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private int INK=0xFFF0F0FA, MUTED=0xFFB0B2CB, MINT=0xFF72F5CA,
            PINK=0xFFFF7BC8, PANEL=0xDD171D30, LINE=0xFF343B53;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private StockHome stockHome;
    private final LinkedHashSet<String> favorites = new LinkedHashSet<>();
    private List<AppCatalog.Entry> apps = new ArrayList<>();
    private boolean expanded, drawerOpen, managing, loaded, resumed;
    private String query="";
    private FrameLayout root;
    private LinearLayout page;
    private AlertDialog dialog;
    private Runnable pauseTick;
    private int catalogGeneration=0;
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { refreshApps(); }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("neonfold",MODE_PRIVATE);
        stockHome=new StockHome(this,prefs,new StockHome.Callbacks(){
            public void openDrawer(){MainActivity.this.openDrawer(false);}
            public void closeDrawer(){home();}
            public void launch(AppCatalog.Entry app){launchNow(app);}
            public void settings(){showSettings();}
            public void redraw(){render();}
            public void queryChanged(String value){query=value;}
        });
        String stored=prefs.getString("favorites", "");
        if(!stored.isEmpty()) favorites.addAll(Arrays.asList(stored.split("\n")));
        if(state!=null) {
            drawerOpen=state.getBoolean("drawer");
            managing=state.getBoolean("managing");
            query=state.getString("query", "");
        }
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        IntentFilter filter=new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        if(android.os.Build.VERSION.SDK_INT>=33) registerReceiver(packages,filter,Context.RECEIVER_EXPORTED);
        else registerReceiver(packages,filter);
        render();
    }
    @Override protected void onResume() { super.onResume(); resumed=true; refreshApps(); }
    @Override protected void onStart() {super.onStart();stockHome.start();}
    @Override protected void onStop() {stockHome.stop();super.onStop();}
    @Override protected void onPause() { resumed=false; dismissDialog(); super.onPause(); }
    @Override protected void onDestroy() {
        catalogGeneration++;
        executor.shutdownNow();
        unregisterReceiver(packages);
        super.onDestroy();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("drawer",drawerOpen); state.putBoolean("managing",managing);
        state.putString("query",query); super.onSaveInstanceState(state);
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent);
        if(Intent.ACTION_MAIN.equals(intent.getAction())) {stockHome.firstPage();home();}
    }
    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config); dismissDialog();stockHome.dismiss();render();
    }
    @Override public void onBackPressed() { home(); }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        stockHome.activityResult(request,result,data);
    }

    private void refreshApps() {
        final int generation=++catalogGeneration;
        executor.execute(() -> {
            List<AppCatalog.Entry> result;
            try { result=AppCatalog.load(this); }
            catch(RuntimeException error) {
                handler.post(() -> { if(!isDestroyed()) toast("Could not load apps. Try returning Home."); });
                return;
            }
            handler.post(() -> {
                if(isDestroyed() || generation!=catalogGeneration) return;
                apps=result; loaded=true;
                if(!prefs.contains("favorites")) seedFavorites();
                render();
            });
        });
    }
    private void seedFavorites() {
        String[] preferred={"com.samsung.android.dialer","com.google.android.dialer",
                "com.google.android.apps.messaging","com.samsung.android.messaging",
                "com.google.android.apps.maps","com.sec.android.app.camera",
                "com.android.chrome","com.sec.android.app.sbrowser","com.android.dialer",
                "com.android.messaging","com.android.camera2","com.android.calendar","com.android.contacts"};
        for(String name:preferred) for(AppCatalog.Entry app:apps)
            if(app.component.getPackageName().equals(name) && favorites.size()<6) favorites.add(app.key());
        saveFavorites();
    }
    private void saveFavorites() { prefs.edit().putString("favorites",String.join("\n",favorites)).apply(); }
    private List<AppCatalog.Entry> favoriteApps() {
        List<AppCatalog.Entry> result=new ArrayList<>();
        for(String key:favorites) for(AppCatalog.Entry app:apps) if(app.key().equals(key)) result.add(app);
        return result;
    }
    private int displayShortSide() {
        android.graphics.Rect bounds=getWindowManager().getMaximumWindowMetrics().getBounds();
        return Math.round(Math.min(bounds.width(),bounds.height()) / getResources().getDisplayMetrics().density);
    }
    boolean isCatalogReady() { return loaded; }
    HomeLayout innerLayout() {return stockHome.layout;}
    private int windowWidth() {
        return Math.round(getWindowManager().getCurrentWindowMetrics().getBounds().width()
                /getResources().getDisplayMetrics().density);
    }
    private void render() {
        expanded=ModePolicy.isExpanded(prefs.getString("mode","auto"),displayShortSide(),prefs.getInt("threshold",600));
        boolean inner=expanded && !managing;
        boolean palm=!inner && "palm".equals(prefs.getString("theme","neon"));
        INK=palm?0xFF23352D:0xFFF0F0FA;
        MUTED=palm?0xFF485B4A:0xFFB0B2CB;
        MINT=palm?0xFF294D3B:0xFF72F5CA;
        PINK=palm?0xFF394D32:0xFFFF7BC8;
        PANEL=palm?0xDDD0D8B3:0xDD171D30;
        LINE=palm?0xFF7E9071:0xFF343B53;
        root=new FrameLayout(this);
        if(inner) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            root.setBackgroundColor(Color.TRANSPARENT);
            View scrim=new View(this);
            scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    drawerOpen?new int[]{0xDD1F293B,0xEE182232}:new int[]{0x10000000,0x44000000}));
            root.addView(scrim,new FrameLayout.LayoutParams(-1,-1));
        } else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF0C101D));
            root.setBackgroundColor(palm?0xFFBEC9A3:0xFF0C101D);
            if(!palm) root.addView(new SkylineView(this),new FrameLayout.LayoutParams(-1,-1));
        }
        page=column();
        int horizontal=dp(inner?16:24);
        page.setPadding(horizontal,0,horizontal,0);
        root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        root.setOnApplyWindowInsetsListener((view,insets) -> {
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());
            page.setPadding(horizontal+bars.left,bars.top+dp(inner?4:12),horizontal+bars.right,Math.max(bars.bottom,ime.bottom)+dp(inner?4:12));
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        getWindow().getInsetsController().setSystemBarsAppearance(palm?
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS:0,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        root.requestApplyInsets();
        stockHome.setApps(apps);
        if(inner) {
            if(drawerOpen)stockHome.renderDrawer(page,query);else stockHome.renderHome(page);
        } else if(drawerOpen) renderDrawer(); else renderCoverHome();
    }
    private void renderCoverHome() {
        boolean palm="palm".equals(prefs.getString("theme","neon"));
        LinearLayout header=row();
        TextView brand=text("RETRO / FOLD",12,MINT,true);
        header.addView(brand,new LinearLayout.LayoutParams(0,dp(48),1));
        Button settings=button("SETUP",this::showSettings);
        settings.setId(R.id.settings_button);
        header.addView(settings,new LinearLayout.LayoutParams(dp(84),dp(48)));
        page.addView(header);

        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        LinearLayout body=column(); body.setPadding(0,dp(28),0,dp(16));
        scroll.addView(body); page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView mode=text("A LITTLE LESS. A LITTLE BETTER.",11,MUTED,true);
        mode.setId(R.id.mode_label); body.addView(mode);
        TextClock clock=new TextClock(this);
        clock.setFormat12Hour("h:mm"); clock.setFormat24Hour("HH:mm");
        clock.setTextSize(70); clock.setTextColor(INK);
        clock.setTypeface(Typeface.create("monospace",Typeface.NORMAL));
        body.addView(clock);
        TextClock date=new TextClock(this); date.setFormat12Hour("EEEE, MMM d"); date.setFormat24Hour("EEEE, MMM d");
        date.setTextColor(MUTED); date.setTextSize(15); body.addView(date);
        space(body,30);

        LinearLayout section=row();
        section.addView(text("ESSENTIALS",11,MINT,true),new LinearLayout.LayoutParams(0,dp(44),1));
        section.addView(button("EDIT",() -> openDrawer(true)),new LinearLayout.LayoutParams(dp(70),dp(44)));
        body.addView(section);
        LinearLayout favoritesBox=column(); favoritesBox.setId(R.id.favorites_container);
        body.addView(favoritesBox);
        List<AppCatalog.Entry> pinned=favoriteApps();
        if(!loaded) favoritesBox.addView(text("Loading your apps…",16,MUTED,false));
        else if(pinned.isEmpty()) {
            favoritesBox.addView(text("Make room for what matters.",22,INK,false));
            favoritesBox.addView(button("+ CHOOSE YOUR APPS",() -> openDrawer(true)));
        } else {
            for(AppCatalog.Entry app:pinned) {
                LinearLayout item=row(); item.setPadding(dp(6),dp(5),dp(12),dp(5));
                item.setBackground(shape(PANEL,LINE,12));
                item.addView(icon(app),new LinearLayout.LayoutParams(dp(46),dp(46)));
                TextView title=text(app.label,17,INK,false); title.setPadding(dp(12),0,0,0);
                item.addView(title,new LinearLayout.LayoutParams(0,-1,1));
                item.addView(text("↗",19,MINT,true),new LinearLayout.LayoutParams(dp(24),-1));
                item.setOnClickListener(v -> launch(app)); item.setOnLongClickListener(v -> { appActions(app); return true; });
                LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(62)); params.bottomMargin=dp(8);
                favoritesBox.addView(item,params);
            }
        }
        space(body,22);
        body.addView(text("Less scrolling. More living.",13,MUTED,false));

        LinearLayout status=row();
        String modeOverride=prefs.getString("mode","auto");
        status.addView(text("FOCUS"+("auto".equals(modeOverride)?"  •  AUTO":"  •  PREVIEW"),10,MINT,true),new LinearLayout.LayoutParams(0,dp(36),1));
        Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level=battery==null?-1:battery.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        int scale=battery==null?100:battery.getIntExtra(BatteryManager.EXTRA_SCALE,100);
        status.addView(text(level<0?"":Math.round(level*100f/Math.max(1,scale))+"%",11,MUTED,true)); page.addView(status);
        Button drawer=button("ALL APPS   ↑",() -> openDrawer(false));
        drawer.setId(R.id.drawer_button); drawer.setTextColor(palm?0xFFE0E7CC:0xFF0C101D); drawer.setBackground(shape(MINT,MINT,palm?3:16));
        page.addView(drawer,new LinearLayout.LayoutParams(-1,dp(56)));
        // A normal upward fling opens the drawer without consuming taps or scrolls.
        android.view.GestureDetector gestures=new android.view.GestureDetector(this,new android.view.GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(android.view.MotionEvent event) { return true; }
            @Override public boolean onFling(android.view.MotionEvent first,android.view.MotionEvent last,float vx,float vy) {
                if(first!=null && first.getY()-last.getY()>dp(80) && vy<-500 && Math.abs(vy)>Math.abs(vx)) { openDrawer(false); return true; }
                return false;
            }
        });
        // Listen over blank home space; scrolling favorites keeps its normal behavior.
        body.setOnTouchListener((v,event) -> {
            if(event.getAction()==android.view.MotionEvent.ACTION_UP) v.performClick();
            return gestures.onTouchEvent(event);
        });
    }
    private void renderDrawer() {
        LinearLayout title=row();
        title.addView(text(managing?"Choose essentials":"All apps",28,INK,false),new LinearLayout.LayoutParams(0,dp(64),1));
        Button done=button("DONE",this::home); done.setId(R.id.close_drawer);
        title.addView(done,new LinearLayout.LayoutParams(dp(72),dp(48))); page.addView(title);
        page.addView(text(managing?"Tap to pin or unpin. Long-press for app options.":"Tap to open. Long-press to edit favorites.",12,MUTED,false));
        space(page,16);
        EditText search=new EditText(this); search.setId(R.id.search_field);
        search.setSingleLine(true); search.setTextColor(INK); search.setHintTextColor(MUTED);
        search.setHint("Search your apps"); search.setTextSize(16);
        search.setPadding(dp(18),0,dp(18),0); search.setBackground(shape(PANEL,LINE,14));
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        page.addView(search,new LinearLayout.LayoutParams(-1,dp(54)));
        TextView count=text("",11,MUTED,true); count.setPadding(0,dp(8),0,dp(8)); page.addView(count);
        GridView grid=new GridView(this); grid.setId(R.id.apps_grid);
        grid.setNumColumns(Math.max(2,Math.min(7,(windowWidth()-48)/90)));
        grid.setVerticalSpacing(dp(12)); grid.setHorizontalSpacing(dp(4));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH); grid.setClipToPadding(false);
        TextView empty=text(loaded?"No apps match your search.":"Loading your apps…",16,MUTED,false); empty.setGravity(Gravity.CENTER);
        FrameLayout content=new FrameLayout(this); content.addView(grid,new FrameLayout.LayoutParams(-1,-1));
        content.addView(empty,new FrameLayout.LayoutParams(-1,-1)); grid.setEmptyView(empty);
        page.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        AppsAdapter adapter=new AppsAdapter(); grid.setAdapter(adapter);
        Runnable update=() -> {
            adapter.filtered=AppCatalog.filter(apps,query);
            count.setText(adapter.filtered.size()+" APPS"+(managing?"  /  "+favoriteApps().size()+" PINNED":""));
            adapter.notifyDataSetChanged();
        };
        search.setText(query); search.setSelection(query.length()); update.run();
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) { query=s.toString(); update.run(); }
            public void afterTextChanged(Editable text) {}
        });
        grid.setOnItemClickListener((parent,view,position,id) -> {
            AppCatalog.Entry app=adapter.filtered.get(position);
            if(managing) { toggleFavorite(app); update.run(); } else launch(app);
        });
        grid.setOnItemLongClickListener((parent,view,position,id) -> { appActions(adapter.filtered.get(position)); return true; });
        search.setOnEditorActionListener((view,action,event) -> {
            if(adapter.filtered.size()==1 && !managing) { launch(adapter.filtered.get(0)); return true; }
            return false;
        });
    }
    private final class AppsAdapter extends BaseAdapter {
        List<AppCatalog.Entry> filtered=new ArrayList<>();
        public int getCount(){return filtered.size();}
        public Object getItem(int position){return filtered.get(position);}
        public long getItemId(int position){return position;}
        public View getView(int position,View convert,ViewGroup parent){return appTile(filtered.get(position),true);}
    }
    private View appTile(AppCatalog.Entry app,boolean inDrawer) {
        LinearLayout tile=column(); tile.setGravity(Gravity.CENTER); tile.setPadding(dp(3),dp(8),dp(3),dp(8));
        FrameLayout iconFrame=new FrameLayout(this);
        iconFrame.addView(icon(app),new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER));
        if(managing && inDrawer) {
            TextView badge=text(favorites.contains(app.key())?"●":"+",18,favorites.contains(app.key())?MINT:MUTED,true);
            iconFrame.addView(badge,new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.TOP|Gravity.END));
        }
        tile.addView(iconFrame,new LinearLayout.LayoutParams(dp(68),dp(56)));
        TextView name=text(app.label,12,INK,false); name.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tile.addView(name,new LinearLayout.LayoutParams(-1,dp(38)));
        tile.setContentDescription(app.label+(managing?(favorites.contains(app.key())?", pinned. Tap to unpin.":", tap to pin."):""));
        tile.setBackground(shape(0x121D243D,0x00343B53,12));
        if(!inDrawer) {
            tile.setOnClickListener(v -> launch(app));
            tile.setOnLongClickListener(v -> { appActions(app); return true; });
        }
        return tile;
    }
    private View icon(AppCatalog.Entry app) {
        String style=prefs.getString("icons","pixel");
        if("pixel".equals(style)) return new PixelIcon(this,app.label,app.key().hashCode(),"palm".equals(prefs.getString("theme","neon")));
        Drawable drawable=null;
        try { if(drawable==null) drawable=app.icon(); } catch(RuntimeException ignored) {}
        if(drawable==null) return new PixelIcon(this,app.label,app.key().hashCode(),"palm".equals(prefs.getString("theme","neon")));
        ImageView image=new ImageView(this); image.setImageDrawable(drawable); image.setPadding(dp(4),dp(4),dp(4),dp(4));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER); image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }
    private void toggleFavorite(AppCatalog.Entry app) {
        if(!favorites.remove(app.key())) favorites.add(app.key()); saveFavorites();
    }
    private void appActions(AppCatalog.Entry app) {
        dismissDialog();
        dialog=new AlertDialog.Builder(this).setTitle(app.label)
            .setItems(new String[]{favorites.contains(app.key())?"Remove from essentials":"Add to essentials","App info"},(d,which) -> {
                if(which==0) { toggleFavorite(app); render(); }
                else {
                    Intent intent=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.parse("package:"+app.component.getPackageName()));
                    safeStart(intent);
                }
            }).setNegativeButton("Cancel",null).show();
    }
    private void launch(AppCatalog.Entry app) {
        if(ModePolicy.needsPause(expanded,prefs.getBoolean("pause",true),favorites.contains(app.key()))) {
            hideKeyboard(); dismissDialog();
            dialog=new AlertDialog.Builder(this).setTitle("A moment for intention")
                .setMessage("You chose "+app.label+".\nTake a breath before continuing.")
                .setPositiveButton("Wait 3 seconds",null).setNegativeButton("Stay here",null).create();
            dialog.show();
            AlertDialog gate=dialog;
            Button open=gate.getButton(AlertDialog.BUTTON_POSITIVE); open.setEnabled(false);
            final long deadline=android.os.SystemClock.elapsedRealtime()+3000;
            pauseTick=new Runnable(){public void run(){
                if(!gate.isShowing() || !resumed) return;
                long remaining=deadline-android.os.SystemClock.elapsedRealtime();
                if(remaining<=0) { open.setText("Open app"); open.setEnabled(true); }
                else { open.setText("Wait "+(remaining+999)/1000+" seconds"); handler.postDelayed(this,200); }
            }};
            open.setOnClickListener(v -> { dismissDialog(); launchNow(app); });
            handler.post(pauseTick);
        } else launchNow(app);
    }
    private void launchNow(AppCatalog.Entry app) {
        hideKeyboard();
        try { AppCatalog.launch(this,app); }
        catch(RuntimeException error) { toast("This app is unavailable. Its profile may be locked or the app was removed."); refreshApps(); }
    }
    private void showSettings() {
        dismissDialog(); hideKeyboard();
        ScrollView scroll=new ScrollView(this); LinearLayout settings=column();
        settings.setPadding(dp(24),dp(8),dp(24),dp(12)); scroll.addView(settings);
        settings.addView(text("Two screens. Your rules.",18,INK,false)); space(settings,12);
        settings.addView(button("SET AS DEFAULT HOME",this::requestHome));
        settings.addView(button("CHOOSE ESSENTIAL APPS",() -> { dismissDialog(); openDrawer(true); }));
        space(settings,12);
        settings.addView(text("LAYOUT",11,MINT,true));
        String[] modes={"auto","outer","inner"}; String[] labels={"Automatic","Preview cover screen","Preview unfolded screen"};
        for(int i=0;i<modes.length;i++) {
            final String value=modes[i];
            android.widget.RadioButton radio=new android.widget.RadioButton(this); radio.setText(labels[i]); radio.setTextColor(INK);
            radio.setChecked(value.equals(prefs.getString("mode","auto")));
            radio.setOnClickListener(v -> { prefs.edit().putString("mode",value).apply(); dismissDialog(); render(); });
            settings.addView(radio);
        }
        if(expanded)settings.addView(button("ADD WIDGET TO HOME",() -> {dismissDialog();stockHome.chooseWidget();}));
        space(settings,12); settings.addView(text("COVER SCREEN APPEARANCE",11,MINT,true));
        settings.addView(button("NEON DUSK",() -> { prefs.edit().putString("theme","neon").apply(); dismissDialog(); render(); }));
        settings.addView(button("PALM ORGANIZER",() -> { prefs.edit().putString("theme","palm").apply(); dismissDialog(); render(); }));
        space(settings,12); settings.addView(text("COVER SCREEN ICONS",11,MINT,true));
        String[] styles={"pixel","system"};
        String[] names={"Original pixel symbols","Regular app icons"};
        for(int i=0;i<styles.length;i++) {
            final String style=styles[i];
            android.widget.RadioButton radio=new android.widget.RadioButton(this); radio.setText(names[i]); radio.setTextColor(INK);
            radio.setChecked(style.equals(prefs.getString("icons","pixel")));
            radio.setOnClickListener(v -> { prefs.edit().putString("icons",style).apply(); dismissDialog(); render(); });
            settings.addView(radio);
        }
        space(settings,12);
        Switch pause=new Switch(this); pause.setText("Pause before other apps on cover"); pause.setTextSize(14); pause.setTextColor(INK);
        pause.setPadding(0,dp(8),0,dp(8)); pause.setChecked(prefs.getBoolean("pause",true));
        pause.setOnCheckedChangeListener((view,on) -> prefs.edit().putBoolean("pause",on).apply()); settings.addView(pause);
        space(settings,12);
        TextView threshold=text("Expanded display threshold: "+prefs.getInt("threshold",600)+" dp",13,INK,false); settings.addView(threshold);
        SeekBar slider=new SeekBar(this); slider.setMax(360); slider.setProgress(prefs.getInt("threshold",600)-480);
        slider.setContentDescription("Expanded display threshold in dp");
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int progress,boolean fromUser) { threshold.setText("Expanded display threshold: "+(480+progress)+" dp"); }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) { prefs.edit().putInt("threshold",480+bar.getProgress()).apply(); }
        }); settings.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));
        settings.addView(text("Active display short side: "+displayShortSide()+" dp\nDefault threshold: 600 dp. Raise it if the cover shows the expanded layout; lower it if the inner display stays compact.",12,MUTED,false));
        space(settings,16);
        settings.addView(button("ANDROID HOME APP SETTINGS",() -> safeStart(new Intent(Settings.ACTION_HOME_SETTINGS))));
        space(settings,12);
        settings.addView(text("PROTOTYPE 0.2\nUnfolded Home uses regular app icons, your system wallpaper, independent pages, dock, folders and widgets. Long-press empty space for Home options; hold an icon to move it.\n\nRetro themes apply only to the cover screen. The cover pause applies only to launches from this launcher.\n\nPersonal-profile apps only. Samsung taskbar/Recents integrations, notification badges and importing One UI layouts are not implemented.",12,MUTED,false));
        settings.setBackgroundColor(!expanded && "palm".equals(prefs.getString("theme","neon"))?0xFFBEC9A3:0xFF0C101D);
        dialog=new AlertDialog.Builder(this).setTitle("Retro Fold setup").setView(scroll)
            .setPositiveButton("Done",(d,which) -> render()).show();
    }
    private void requestHome() {
        RoleManager roles=getSystemService(RoleManager.class);
        if(roles.isRoleHeld(RoleManager.ROLE_HOME)) { toast("Retro Fold is already your home app."); return; }
        dismissDialog();
        if(roles.isRoleAvailable(RoleManager.ROLE_HOME)) safeStart(roles.createRequestRoleIntent(RoleManager.ROLE_HOME));
        else safeStart(new Intent(Settings.ACTION_HOME_SETTINGS));
    }
    private void openDrawer(boolean edit) { hideKeyboard(); drawerOpen=true; managing=edit; query=""; render(); }
    private void home() { dismissDialog();stockHome.dismiss();hideKeyboard();drawerOpen=false;managing=false;query="";render(); }
    private void dismissDialog() {
        if(pauseTick!=null) { handler.removeCallbacks(pauseTick); pauseTick=null; }
        if(dialog!=null) { dialog.dismiss(); dialog=null; }
    }
    private void safeStart(Intent intent) { try { startActivity(intent); } catch(RuntimeException error) { toast("This settings page is unavailable on your phone."); } }
    private void hideKeyboard() {
        View focus=getCurrentFocus(); if(focus!=null) getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(),0);
    }
    private void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_LONG).show(); }
    private LinearLayout column() { LinearLayout layout=new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); return layout; }
    private LinearLayout row() { LinearLayout layout=new LinearLayout(this); layout.setOrientation(LinearLayout.HORIZONTAL); layout.setGravity(Gravity.CENTER_VERTICAL); return layout; }
    private TextView text(String value,float size,int color,boolean mono) {
        TextView text=new TextView(this); text.setText(value); text.setTextSize(size); text.setTextColor(color);
        text.setGravity(Gravity.CENTER_VERTICAL); text.setIncludeFontPadding(false);
        if(mono) { text.setTypeface(Typeface.MONOSPACE); text.setLetterSpacing(0.06f); }
        return text;
    }
    private Button button(String title,Runnable action) {
        Button button=new Button(this); button.setText(title); button.setTextSize(11); button.setTextColor(MINT);
        button.setTypeface(expanded?Typeface.DEFAULT:Typeface.MONOSPACE); button.setAllCaps(false);
        button.setMinHeight(dp(48)); button.setMinimumHeight(dp(48)); button.setPadding(dp(10),0,dp(10),0);
        button.setBackground(shape(0x00171D30,0x00343B53,12)); button.setOnClickListener(v -> action.run()); return button;
    }
    private GradientDrawable shape(int fill,int stroke,int radius) {
        GradientDrawable drawable=new GradientDrawable(); drawable.setColor(fill); drawable.setCornerRadius(dp(radius)); drawable.setStroke(dp(1),stroke); return drawable;
    }
    private void space(LinearLayout parent,int height) { parent.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height))); }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}
