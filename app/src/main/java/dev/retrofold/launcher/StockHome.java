package dev.retrofold.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.SearchManager;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Conventional inner home. No cover-screen theme, artwork, or favorites are used here. */
final class StockHome {
    interface Callbacks {
        void openDrawer();
        void closeDrawer();
        void launch(AppCatalog.Entry app);
        void settings();
        void redraw();
        void queryChanged(String query);
    }
    private static final int BIND_WIDGET=2101, CONFIGURE_WIDGET=2102;
    private final Activity activity;
    private final SharedPreferences preferences;
    private final Callbacks callbacks;
    private final AppWidgetHost widgetHost;
    private final AppWidgetManager widgetManager;
    private final Handler handler=new Handler(Looper.getMainLooper());
    final HomeLayout layout;
    private List<AppCatalog.Entry> apps=new ArrayList<>();
    private LinearLayout dots,dragBar;
    private HomePager pager;
    private int currentPage;
    private AlertDialog dialog;
    private Runnable pageHover;
    private final java.util.Map<Integer,AppWidgetHostView> widgetViews=new java.util.HashMap<>();
    private static final class DragItem {
        final boolean dock; final int page,cell;
        DragItem(boolean dock,int page,int cell) {this.dock=dock;this.page=page;this.cell=cell;}
    }
    StockHome(Activity activity,SharedPreferences preferences,Callbacks callbacks) {
        this.activity=activity;this.preferences=preferences;this.callbacks=callbacks;
        layout=new HomeLayout(preferences);
        widgetHost=new AppWidgetHost(activity,2002);
        widgetManager=AppWidgetManager.getInstance(activity);
        currentPage=preferences.getInt("inner_page",0);
    }
    void start() { try {widgetHost.startListening();} catch(RuntimeException ignored) {} }
    void stop() { widgetHost.stopListening(); dismiss(); }
    void dismiss() { if(dialog!=null) {dialog.dismiss();dialog=null;} if(pageHover!=null) handler.removeCallbacks(pageHover); }
    void setApps(List<AppCatalog.Entry> apps) {this.apps=apps;layout.seed(apps);}
    int selectedPage() {return currentPage;}
    void firstPage() {currentPage=0;preferences.edit().putInt("inner_page",0).apply();}

    void renderHome(LinearLayout parent) {
        parent.setId(R.id.stock_home);
        dragBar=row(); dragBar.setVisibility(View.GONE);
        dragBar.addView(dragTarget("Remove",false),new LinearLayout.LayoutParams(0,dp(48),1));
        dragBar.addView(dragTarget("App info",true),new LinearLayout.LayoutParams(0,dp(48),1));
        parent.addView(dragBar,new LinearLayout.LayoutParams(-1,dp(48)));

        pager=new HomePager(activity,new HomePager.Listener(){
            public void pageChanged(int page) {
                currentPage=page; preferences.edit().putInt("inner_page",page).apply();updateDots();
            }
            public void openDrawer() { callbacks.openDrawer(); }
        });
        pager.setId(R.id.home_pages);
        for(int p=0;p<layout.pages.size();p++) pager.addPage(homePage(p));
        parent.addView(pager,new LinearLayout.LayoutParams(-1,0,1));
        dots=row(); dots.setGravity(Gravity.CENTER); dots.setId(R.id.home_page_indicator);
        parent.addView(dots,new LinearLayout.LayoutParams(-1,dp(28)));
        updateDots(); pager.select(currentPage,false);

        LinearLayout dock=row();dock.setId(R.id.stock_dock);dock.setGravity(Gravity.CENTER);
        dock.setPadding(dp(8),dp(6),dp(8),dp(4));
        dock.setBackground(shape(0x18FFFFFF,30));
        for(int slot=0;slot<HomeLayout.DOCK_SIZE;slot++) {
            final int index=slot;
            FrameLayout cell=new FrameLayout(activity);
            HomeLayout.Item item=layout.dock[slot];
            if(item!=null) {
                View tile=itemView(item,false);cell.addView(tile,new FrameLayout.LayoutParams(-1,-1));
                tile.setOnClickListener(v -> openItem(item));
                tile.setOnLongClickListener(v -> startDrag(tile,new DragItem(true,0,index)));
            } else {
                cell.setContentDescription("Empty dock slot "+(slot+1));
                cell.setOnLongClickListener(v -> {homeOptions();return true;});
            }
            dropTarget(cell,true,0,index);
            dock.addView(cell,new LinearLayout.LayoutParams(0,dp(70),1));
        }
        LinearLayout drawerTile=column();drawerTile.setGravity(Gravity.CENTER);
        DrawerIcon drawerIcon=new DrawerIcon(activity);
        drawerTile.addView(drawerIcon,new LinearLayout.LayoutParams(dp(50),dp(50)));
        drawerTile.setId(R.id.drawer_button);drawerTile.setContentDescription("Apps");
        drawerTile.setOnClickListener(v -> callbacks.openDrawer());
        drawerTile.setOnLongClickListener(v -> {homeOptions();return true;});
        dock.addView(drawerTile,new LinearLayout.LayoutParams(0,dp(70),1));
        parent.addView(dock,new LinearLayout.LayoutParams(-1,dp(82)));
    }
    private View homePage(int pageIndex) {
        LinearLayout page=column();page.setPadding(dp(6),dp(12),dp(6),0);
        page.setOnLongClickListener(v -> {homeOptions();return true;});
        FrameLayout widgetArea=new FrameLayout(activity);widgetArea.setId(pageIndex==0?R.id.widget_area:View.NO_ID);
        int widgetId=layout.pages.get(pageIndex).widgetId;
        AppWidgetProviderInfo provider=widgetId<0?null:widgetManager.getAppWidgetInfo(widgetId);
        if(provider!=null) {
            AppWidgetHostView host=widgetViews.get(widgetId);
            if(host==null) {host=widgetHost.createView(activity,widgetId,provider);widgetViews.put(widgetId,host);}
            if(host.getParent() instanceof ViewGroup) ((ViewGroup)host.getParent()).removeView(host);
            widgetArea.addView(host,new FrameLayout.LayoutParams(-1,-1));
            AppWidgetHostView widget=host;
            widgetArea.post(() -> {
                int width=Math.round(widgetArea.getWidth()/activity.getResources().getDisplayMetrics().density);
                int height=Math.round(widgetArea.getHeight()/activity.getResources().getDisplayMetrics().density);
                widget.updateAppWidgetSize(null,width,height,width,height);
            });
            widget.setOnLongClickListener(v -> {widgetOptions(pageIndex);return true;});
        } else if(pageIndex==0 && preferences.getBoolean("inner_clock",true)) {
            LinearLayout clock=column();clock.setPadding(dp(18),dp(20),dp(18),dp(12));
            TextClock time=new TextClock(activity);time.setFormat12Hour("h:mm");time.setFormat24Hour("HH:mm");
            time.setTextSize(46);time.setTextColor(Color.WHITE);time.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));
            time.setShadowLayer(dp(4),0,dp(1),0x44000000);clock.addView(time);
            TextClock date=new TextClock(activity);date.setFormat12Hour("EEE, MMM d");date.setFormat24Hour("EEE, MMM d");
            date.setTextSize(15);date.setTextColor(Color.WHITE);clock.addView(date);
            clock.setOnClickListener(v -> safeStart(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)));
            clock.setOnLongClickListener(v -> {clockOptions();return true;});
            widgetArea.addView(clock,new FrameLayout.LayoutParams(-1,-1));
        } else widgetArea.setOnLongClickListener(v -> {homeOptions();return true;});
        int widgetHeight=preferences.getInt("widget_height_"+pageIndex,170);
        page.addView(widgetArea,new LinearLayout.LayoutParams(-1,dp(widgetHeight)));

        HomeGrid grid=new HomeGrid(activity);
        for(int index=0;index<HomeLayout.CELLS;index++) {
            final int cellIndex=index;
            FrameLayout cell=new FrameLayout(activity);
            HomeLayout.Item item=layout.pages.get(pageIndex).cells[index];
            if(item!=null) {
                View tile=itemView(item,true);cell.addView(tile,new FrameLayout.LayoutParams(-1,-1));
                tile.setOnClickListener(v -> openItem(item));
                tile.setOnLongClickListener(v -> startDrag(tile,new DragItem(false,pageIndex,cellIndex)));
            } else {
                cell.setContentDescription("Empty home position "+(index+1));
                cell.setOnLongClickListener(v -> {homeOptions();return true;});
            }
            dropTarget(cell,false,pageIndex,index);grid.addView(cell);
        }
        page.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        return page;
    }
    private View itemView(HomeLayout.Item item,boolean label) {
        LinearLayout tile=column();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(2),dp(3),dp(2),dp(3));
        if(item.folder()) {
            android.widget.GridLayout folder=new android.widget.GridLayout(activity);
            folder.setColumnCount(3);folder.setRowCount(3);folder.setPadding(dp(7),dp(7),dp(7),dp(7));
            folder.setBackground(shape(0xBBD7DDE8,15));
            for(int i=0;i<Math.min(item.apps.size(),9);i++) {
                AppCatalog.Entry entry=find(item.apps.get(i));
                ImageView mini=nativeIcon(entry);
                android.widget.GridLayout.LayoutParams params=new android.widget.GridLayout.LayoutParams();
                params.width=dp(12);params.height=dp(12);params.setMargins(dp(1),dp(1),dp(1),dp(1));folder.addView(mini,params);
            }
            tile.addView(folder,new LinearLayout.LayoutParams(dp(56),dp(56)));
        } else tile.addView(nativeIcon(find(item.apps.get(0))),new LinearLayout.LayoutParams(dp(56),dp(56)));
        String title=item.folder()?(item.name==null?"Folder":item.name):appLabel(item.apps.get(0));
        if(label) {
            TextView text=text(title,12,Color.WHITE);text.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
            text.setMaxLines(2);text.setEllipsize(android.text.TextUtils.TruncateAt.END);text.setShadowLayer(dp(3),0,dp(1),0x66000000);
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(34));params.topMargin=dp(5);tile.addView(text,params);
        }
        tile.setContentDescription(title);
        return tile;
    }
    private ImageView nativeIcon(AppCatalog.Entry app) {
        ImageView icon=new ImageView(activity);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try {if(app!=null) icon.setImageDrawable(app.icon());} catch(RuntimeException ignored) {}
        if(icon.getDrawable()==null) icon.setImageDrawable(activity.getPackageManager().getDefaultActivityIcon());
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return icon;
    }
    private void openItem(HomeLayout.Item item) {
        if(!item.folder()) {AppCatalog.Entry app=find(item.apps.get(0));if(app!=null) callbacks.launch(app);else toast("This app is no longer installed.");return;}
        dismiss();LinearLayout content=column();content.setPadding(dp(24),dp(12),dp(24),dp(24));
        EditText name=new EditText(activity);name.setSingleLine(true);name.setText(item.name==null?"Folder":item.name);
        content.addView(name,new LinearLayout.LayoutParams(-1,dp(56)));
        GridView grid=new GridView(activity);grid.setNumColumns(3);grid.setVerticalSpacing(dp(16));
        List<String> keys=new ArrayList<>(item.apps);
        grid.setAdapter(new BaseAdapter(){
            public int getCount(){return keys.size();}public Object getItem(int p){return keys.get(p);}public long getItemId(int p){return p;}
            public View getView(int p,View old,ViewGroup parent){return itemView(HomeLayout.Item.app(keys.get(p)),true);}
        });
        grid.setOnItemClickListener((parent,view,p,id) -> {AppCatalog.Entry app=find(keys.get(p));if(app!=null){dismiss();callbacks.launch(app);}});
        grid.setOnItemLongClickListener((parent,view,p,id) -> {
            String key=keys.get(p);item.apps.remove(key);layout.add(key,currentPage);layout.save();dismiss();callbacks.redraw();return true;
        });
        content.addView(grid,new LinearLayout.LayoutParams(-1,dp(Math.min(3,(keys.size()+2)/3)*110)));
        dialog=new AlertDialog.Builder(activity).setView(content).setPositiveButton("Done",(d,w) -> {
            item.name=name.getText().toString().trim();if(item.name.isEmpty())item.name="Folder";layout.save();callbacks.redraw();
        }).setNegativeButton("Add apps",(d,w) -> chooseFolderApps(item)).create();dialog.show();
    }
    private void chooseFolderApps(HomeLayout.Item item) {
        CharSequence[] names=new CharSequence[apps.size()];boolean[] checked=new boolean[apps.size()];
        for(int i=0;i<apps.size();i++){names[i]=apps.get(i).label;checked[i]=item.apps.contains(apps.get(i).key());}
        dialog=new AlertDialog.Builder(activity).setTitle("Folder apps").setMultiChoiceItems(names,checked,(d,p,on) -> checked[p]=on)
            .setPositiveButton("Done",(d,w) -> {
                List<String> selected=new ArrayList<>();for(int i=0;i<checked.length;i++)if(checked[i])selected.add(apps.get(i).key());
                if(!selected.isEmpty()){item.apps.clear();item.apps.addAll(selected);layout.save();}callbacks.redraw();
            }).setNegativeButton("Cancel",null).show();
    }
    private boolean startDrag(View tile,DragItem source) {
        dismiss();dragBar.setVisibility(View.VISIBLE);
        return tile.startDragAndDrop(ClipData.newPlainText("home item",""),new View.DragShadowBuilder(tile),source,0);
    }
    private void dropTarget(View view,boolean dock,int page,int cell) {
        view.setOnDragListener((target,event) -> {
            if(!(event.getLocalState() instanceof DragItem))return false;
            switch(event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED: return true;
                case DragEvent.ACTION_DRAG_ENTERED:
                    target.setBackground(shape(0x33FFFFFF,18));
                    if(!dock && cell%HomeLayout.COLUMNS==0 && page>0) schedulePage(page-1);
                    if(!dock && cell%HomeLayout.COLUMNS==HomeLayout.COLUMNS-1 && page+1<layout.pages.size())schedulePage(page+1);
                    return true;
                case DragEvent.ACTION_DRAG_EXITED:target.setBackgroundColor(Color.TRANSPARENT);cancelPageHover();return true;
                case DragEvent.ACTION_DROP:
                    DragItem source=(DragItem)event.getLocalState();
                    layout.move(source.dock,source.page,source.cell,dock,page,cell);handler.post(callbacks::redraw);return true;
                case DragEvent.ACTION_DRAG_ENDED:
                    target.setBackgroundColor(Color.TRANSPARENT);dragBar.setVisibility(View.GONE);cancelPageHover();return true;
                default:return true;
            }
        });
    }
    private View dragTarget(String title,boolean info) {
        TextView target=text(title,15,Color.WHITE);target.setGravity(Gravity.CENTER);target.setBackground(shape(0x55000000,22));
        target.setOnDragListener((v,event) -> {
            if(!(event.getLocalState() instanceof DragItem))return false;
            if(event.getAction()==DragEvent.ACTION_DROP) {
                DragItem source=(DragItem)event.getLocalState();HomeLayout.Item item=layout.get(source.dock,source.page,source.cell);
                if(info && item!=null && !item.apps.isEmpty()) {
                    AppCatalog.Entry app=find(item.apps.get(0));if(app!=null) appInfo(app);
                } else if(!info) layout.remove(source.dock,source.page,source.cell);
                handler.post(callbacks::redraw);
            }
            if(event.getAction()==DragEvent.ACTION_DRAG_ENDED){dragBar.setVisibility(View.GONE);cancelPageHover();}
            return true;
        });return target;
    }
    private void schedulePage(int page) {cancelPageHover();pageHover=() -> {if(pager!=null)pager.select(page,true);};handler.postDelayed(pageHover,650);}
    private void cancelPageHover(){if(pageHover!=null){handler.removeCallbacks(pageHover);pageHover=null;}}
    private void updateDots() {
        if(dots==null)return;dots.removeAllViews();
        for(int page=0;page<layout.pages.size();page++) {
            final int destination=page;
            TextView dot=text(page==currentPage?"●":"○",11,Color.WHITE);dot.setGravity(Gravity.CENTER);
            dot.setContentDescription("Home page "+(page+1));dot.setOnClickListener(v -> pager.select(destination,true));
            dots.addView(dot,new LinearLayout.LayoutParams(dp(28),dp(28)));
        }
    }
    void renderDrawer(LinearLayout parent,String initialQuery) {
        parent.setId(R.id.stock_drawer);
        LinearLayout toolbar=row();
        TextView back=text("‹",32,Color.WHITE);back.setGravity(Gravity.CENTER);back.setId(R.id.close_drawer);back.setContentDescription("Close apps");
        back.setOnClickListener(v -> callbacks.closeDrawer());toolbar.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        View spacer=new View(activity);toolbar.addView(spacer,new LinearLayout.LayoutParams(0,1,1));
        TextView menu=text("⋮",28,Color.WHITE);menu.setGravity(Gravity.CENTER);menu.setContentDescription("Apps menu");
        menu.setOnClickListener(v -> {
            PopupMenu popup=new PopupMenu(activity,menu);popup.getMenu().add("Home screen settings").setOnMenuItemClickListener(i -> {callbacks.settings();return true;});
            popup.getMenu().add("Sort: alphabetical").setOnMenuItemClickListener(i -> {toast("Apps are sorted alphabetically.");return true;});popup.show();
        });toolbar.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(48)));parent.addView(toolbar);

        GridView grid=new GridView(activity);grid.setId(R.id.apps_grid);
        int width=Math.round(activity.getWindowManager().getCurrentWindowMetrics().getBounds().width()/activity.getResources().getDisplayMetrics().density);
        grid.setNumColumns(Math.max(3,Math.min(6,(width-32)/100)));grid.setVerticalSpacing(dp(22));grid.setHorizontalSpacing(dp(12));
        grid.setPadding(dp(8),dp(20),dp(8),dp(12));grid.setClipToPadding(false);grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        TextView empty=text("No apps found",16,Color.WHITE);empty.setGravity(Gravity.CENTER);
        FrameLayout content=new FrameLayout(activity);content.addView(grid,new FrameLayout.LayoutParams(-1,-1));content.addView(empty,new FrameLayout.LayoutParams(-1,-1));grid.setEmptyView(empty);
        parent.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        class Adapter extends BaseAdapter {
            List<AppCatalog.Entry> filtered=AppCatalog.filter(apps,initialQuery);
            public int getCount(){return filtered.size();}public Object getItem(int p){return filtered.get(p);}public long getItemId(int p){return p;}
            public View getView(int p,View convert,ViewGroup group){return itemView(HomeLayout.Item.app(filtered.get(p).key()),true);}
        }
        Adapter adapter=new Adapter();grid.setAdapter(adapter);
        grid.setOnItemClickListener((p,v,index,id) -> callbacks.launch(adapter.filtered.get(index)));
        grid.setOnItemLongClickListener((p,v,index,id) -> {drawerActions(adapter.filtered.get(index),v);return true;});

        LinearLayout searchBar=row();searchBar.setBackground(shape(0xDDFFFFFF,30));searchBar.setPadding(dp(18),0,dp(12),0);
        TextView glass=text("⌕",26,0xFF344054);searchBar.addView(glass,new LinearLayout.LayoutParams(dp(34),dp(54)));
        EditText search=new EditText(activity);search.setId(R.id.search_field);search.setHint("Search");search.setSingleLine(true);
        search.setTextSize(17);search.setTextColor(0xFF18212F);search.setHintTextColor(0xFF687383);search.setBackgroundColor(Color.TRANSPARENT);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchBar.addView(search,new LinearLayout.LayoutParams(0,dp(54),1));
        TextView clear=text("×",24,0xFF344054);clear.setGravity(Gravity.CENTER);clear.setContentDescription("Clear search");clear.setOnClickListener(v -> search.setText(""));
        searchBar.addView(clear,new LinearLayout.LayoutParams(dp(40),dp(54)));
        LinearLayout.LayoutParams barParams=new LinearLayout.LayoutParams(-1,dp(54));barParams.setMargins(dp(12),dp(12),dp(12),dp(8));parent.addView(searchBar,barParams);
        search.setText(initialQuery);search.setSelection(initialQuery.length());
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void afterTextChanged(Editable e){}
            public void onTextChanged(CharSequence s,int start,int before,int count){callbacks.queryChanged(s.toString());adapter.filtered=AppCatalog.filter(apps,s.toString());adapter.notifyDataSetChanged();}
        });
        search.setOnEditorActionListener((v,action,event) -> {
            if(adapter.filtered.size()==1){callbacks.launch(adapter.filtered.get(0));return true;}return false;
        });
    }
    private void drawerActions(AppCatalog.Entry app,View anchor) {
        PopupMenu menu=new PopupMenu(activity,anchor);
        menu.getMenu().add("Add to Home").setOnMenuItemClickListener(i -> {
            if(layout.add(app.key(),currentPage)){callbacks.closeDrawer();}else toast("All home pages are full.");return true;
        });
        menu.getMenu().add("Add to dock").setOnMenuItemClickListener(i -> {
            CharSequence[] positions=new CharSequence[HomeLayout.DOCK_SIZE];
            for(int p=0;p<positions.length;p++)positions[p]="Position "+(p+1)+(layout.dock[p]==null?"":" — "+appLabel(layout.dock[p].apps.get(0)));
            dialog=new AlertDialog.Builder(activity).setTitle("Dock position").setItems(positions,(d,p) -> {
                layout.dock[p]=HomeLayout.Item.app(app.key());layout.save();callbacks.closeDrawer();
            }).show();return true;
        });
        menu.getMenu().add("App info").setOnMenuItemClickListener(i -> {appInfo(app);return true;});menu.show();
    }
    private void homeOptions() {
        dismiss();dialog=new AlertDialog.Builder(activity).setTitle("Home screen")
            .setItems(new String[]{"Widgets","Wallpaper and style","Add home page","Remove empty home page","Home screen settings","Widget options"},(d,which) -> {
                if(which==0) chooseWidget();
                else if(which==1) safeStart(new Intent(Intent.ACTION_SET_WALLPAPER));
                else if(which==2) {
                    if(layout.pages.size()<8){layout.pages.add(new HomeLayout.Page());layout.save();currentPage=layout.pages.size()-1;callbacks.redraw();}
                } else if(which==3) {
                    HomeLayout.Page page=layout.pages.get(currentPage);boolean empty=page.widgetId<0;
                    for(HomeLayout.Item item:page.cells) if(item!=null)empty=false;
                    if(empty && layout.pages.size()>1){layout.pages.remove(currentPage);currentPage=Math.min(currentPage,layout.pages.size()-1);layout.save();callbacks.redraw();}
                    else toast("Only an empty page can be removed.");
                } else if(which==5) {
                    if(layout.pages.get(currentPage).widgetId>=0)widgetOptions(currentPage);
                    else if(currentPage==0 && preferences.getBoolean("inner_clock",true))clockOptions();
                    else chooseWidget();
                } else callbacks.settings();
            }).setNegativeButton("Cancel",null).show();
    }
    private void clockOptions() {
        dismiss();dialog=new AlertDialog.Builder(activity).setTitle("Clock").setItems(new String[]{"Replace with a widget","Remove clock"},(d,which) -> {
            if(which==0)chooseWidget();else {preferences.edit().putBoolean("inner_clock",false).apply();callbacks.redraw();}
        }).show();
    }
    void chooseWidget() {
        dismiss();List<AppWidgetProviderInfo> providers=new ArrayList<>(widgetManager.getInstalledProviders());
        providers.removeIf(p -> !p.getProfile().equals(android.os.Process.myUserHandle()));
        providers.sort(Comparator.comparing(p -> p.loadLabel(activity.getPackageManager()),String.CASE_INSENSITIVE_ORDER));
        CharSequence[] labels=new CharSequence[providers.size()];
        for(int p=0;p<providers.size();p++) labels[p]=providers.get(p).loadLabel(activity.getPackageManager());
        if(providers.isEmpty()){toast("No widgets are available in this profile.");return;}
        dialog=new AlertDialog.Builder(activity).setTitle("Widgets").setItems(labels,(d,index) -> beginWidget(providers.get(index)))
            .setNegativeButton("Cancel",null).show();
    }
    private void beginWidget(AppWidgetProviderInfo provider) {
        int id=widgetHost.allocateAppWidgetId();
        preferences.edit().putInt("pending_widget",id).putInt("pending_widget_page",currentPage).apply();
        try {
            if(widgetManager.bindAppWidgetIdIfAllowed(id,provider.getProfile(),provider.provider,null)) configureWidget(id);
            else {
                Intent permission=new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,provider.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE,provider.getProfile());
                activity.startActivityForResult(permission,BIND_WIDGET);
            }
        } catch(RuntimeException error){cancelWidget();toast("This widget couldn't be added.");}
    }
    private void configureWidget(int id) {
        AppWidgetProviderInfo provider=widgetManager.getAppWidgetInfo(id);
        if(provider==null){cancelWidget();return;}
        if(provider.configure!=null) {
            try {widgetHost.startAppWidgetConfigureActivityForResult(activity,id,0,CONFIGURE_WIDGET,null);}
            catch(RuntimeException error){cancelWidget();toast("This widget's setup couldn't be opened.");}
        } else finishWidget(id);
    }
    boolean activityResult(int request,int result,Intent data) {
        if(request!=BIND_WIDGET && request!=CONFIGURE_WIDGET)return false;
        int id=preferences.getInt("pending_widget",-1);
        if(result!=Activity.RESULT_OK || id<0){cancelWidget();return true;}
        if(request==BIND_WIDGET)configureWidget(id);else finishWidget(id);return true;
    }
    private void finishWidget(int id) {
        int page=Math.min(preferences.getInt("pending_widget_page",0),layout.pages.size()-1);
        int old=layout.pages.get(page).widgetId;
        if(old>=0){widgetHost.deleteAppWidgetId(old);widgetViews.remove(old);}
        layout.pages.get(page).widgetId=id;layout.save();clearPending();callbacks.closeDrawer();
    }
    private void cancelWidget(){int id=preferences.getInt("pending_widget",-1);if(id>=0)widgetHost.deleteAppWidgetId(id);clearPending();}
    private void clearPending(){preferences.edit().remove("pending_widget").remove("pending_widget_page").apply();}
    private void widgetOptions(int page) {
        dismiss();dialog=new AlertDialog.Builder(activity).setTitle("Widget").setItems(new String[]{"Resize: compact","Resize: large","Remove widget"},(d,which) -> {
            if(which==2){int id=layout.pages.get(page).widgetId;widgetHost.deleteAppWidgetId(id);widgetViews.remove(id);layout.pages.get(page).widgetId=-1;layout.save();}
            else preferences.edit().putInt("widget_height_"+page,which==0?130:240).apply();callbacks.redraw();
        }).show();
    }
    private void appInfo(AppCatalog.Entry app){safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+app.component.getPackageName())));}
    private void safeStart(Intent intent){try{activity.startActivity(intent);}catch(RuntimeException error){toast("This action isn't available on this device.");}}
    private AppCatalog.Entry find(String key){for(AppCatalog.Entry app:apps)if(app.key().equals(key))return app;return null;}
    private String appLabel(String key){AppCatalog.Entry app=find(key);return app==null?"App unavailable":app.label;}
    private void toast(String message){Toast.makeText(activity,message,Toast.LENGTH_SHORT).show();}
    private LinearLayout column(){LinearLayout view=new LinearLayout(activity);view.setOrientation(LinearLayout.VERTICAL);return view;}
    private LinearLayout row(){LinearLayout view=new LinearLayout(activity);view.setOrientation(LinearLayout.HORIZONTAL);view.setGravity(Gravity.CENTER_VERTICAL);return view;}
    private TextView text(String value,float size,int color){TextView view=new TextView(activity);view.setText(value);view.setTextSize(size);view.setTextColor(color);view.setIncludeFontPadding(false);return view;}
    private GradientDrawable shape(int color,int radius){GradientDrawable shape=new GradientDrawable();shape.setColor(color);shape.setCornerRadius(dp(radius));return shape;}
    private int dp(float value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}

    private static final class HomeGrid extends ViewGroup {
        HomeGrid(Context context){super(context);}
        @Override protected void onMeasure(int width,int height){
            int w=MeasureSpec.getSize(width),h=MeasureSpec.getSize(height);
            for(int c=0;c<getChildCount();c++)getChildAt(c).measure(MeasureSpec.makeMeasureSpec(w/HomeLayout.COLUMNS,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h/HomeLayout.ROWS,MeasureSpec.EXACTLY));
            setMeasuredDimension(w,h);
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            int w=r-l,h=b-t;
            for(int c=0;c<getChildCount();c++){
                int col=c%HomeLayout.COLUMNS,row=c/HomeLayout.COLUMNS;
                getChildAt(c).layout(col*w/HomeLayout.COLUMNS,row*h/HomeLayout.ROWS,(col+1)*w/HomeLayout.COLUMNS,(row+1)*h/HomeLayout.ROWS);
            }
        }
    }
    private static final class DrawerIcon extends View {
        private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        DrawerIcon(Context context){super(context);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            paint.setColor(0xCCFFFFFF);float size=Math.min(getWidth(),getHeight());
            for(int y=0;y<3;y++)for(int x=0;x<3;x++)canvas.drawCircle(size*(0.3f+x*0.2f),size*(0.3f+y*0.2f),size*0.045f,paint);
        }
    }
}
