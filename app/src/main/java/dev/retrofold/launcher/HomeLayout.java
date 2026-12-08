package dev.retrofold.launcher;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Inner-screen layout. Intentionally independent of the cover's favorites and appearance. */
final class HomeLayout {
    static final int COLUMNS=6, ROWS=4, CELLS=COLUMNS*ROWS, DOCK_SIZE=5;
    static final class Item {
        String name;
        final List<String> apps=new ArrayList<>();
        static Item app(String key) { Item item=new Item(); item.apps.add(key); return item; }
        boolean folder() { return name!=null || apps.size()>1; }
        Item copy() { Item item=new Item(); item.name=name; item.apps.addAll(apps); return item; }
    }
    static final class Page {
        final Item[] cells=new Item[CELLS];
        int widgetId=-1;
    }
    final List<Page> pages=new ArrayList<>();
    final Item[] dock=new Item[DOCK_SIZE];
    private final SharedPreferences preferences;
    HomeLayout(SharedPreferences preferences) {
        this.preferences=preferences;
        try {
            JSONObject data=new JSONObject(preferences.getString("inner_layout","{}"));
            JSONArray jsonPages=data.optJSONArray("pages");
            if(jsonPages!=null) for(int p=0;p<jsonPages.length();p++) {
                JSONObject saved=jsonPages.getJSONObject(p); Page page=new Page();
                page.widgetId=saved.optInt("widget",-1);
                JSONArray cells=saved.optJSONArray("cells");
                if(cells!=null) for(int c=0;c<Math.min(cells.length(),CELLS);c++) page.cells[c]=decode(cells.optJSONObject(c));
                pages.add(page);
            }
            JSONArray savedDock=data.optJSONArray("dock");
            if(savedDock!=null) for(int d=0;d<Math.min(savedDock.length(),DOCK_SIZE);d++) dock[d]=decode(savedDock.optJSONObject(d));
        } catch(Exception ignored) { pages.clear(); }
        if(pages.isEmpty()) { pages.add(new Page()); pages.add(new Page()); }
    }
    boolean initialized() { return preferences.contains("inner_layout"); }
    void seed(List<AppCatalog.Entry> apps) {
        if(initialized() || apps.isEmpty()) return;
        String[][] preferred={
            {"com.samsung.android.dialer","com.google.android.dialer","com.android.dialer"},
            {"com.google.android.apps.messaging","com.samsung.android.messaging","com.android.messaging"},
            {"com.sec.android.app.sbrowser","com.android.chrome","org.mozilla.firefox","com.android.browser","com.android.deskclock"},
            {"com.sec.android.app.camera","com.android.camera2"},
            {"com.samsung.android.contacts","com.android.contacts","com.google.android.contacts"}
        };
        for(int d=0;d<preferred.length;d++) {
            for(String pkg:preferred[d]) for(AppCatalog.Entry app:apps) {
                if(dock[d]==null && app.component.getPackageName().equals(pkg)) dock[d]=Item.app(app.key());
            }
        }
        String[] homePackages={"com.google.android.apps.photos","com.sec.android.gallery3d","com.android.gallery3d",
            "com.google.android.apps.maps","com.samsung.android.calendar","com.google.android.calendar","com.android.calendar",
            "com.android.vending","com.samsung.android.app.notes","com.android.settings","com.google.android.youtube",
            "com.samsung.android.app.reminder","com.android.contacts"};
        int cell=CELLS-COLUMNS*2;
        for(String pkg:homePackages) for(AppCatalog.Entry app:apps) {
            if(app.component.getPackageName().equals(pkg) && cell<CELLS && !contains(app.key())) pages.get(0).cells[cell++]=Item.app(app.key());
        }
        if(cell==CELLS-COLUMNS*2) for(AppCatalog.Entry app:apps) {
            if(cell>=CELLS) break;
            if(!contains(app.key())) pages.get(0).cells[cell++]=Item.app(app.key());
        }
        save();
    }
    boolean contains(String key) {
        for(Item item:dock) if(item!=null && item.apps.contains(key)) return true;
        for(Page page:pages) for(Item item:page.cells) if(item!=null && item.apps.contains(key)) return true;
        return false;
    }
    boolean add(String key,int preferredPage) {
        int page=Math.min(Math.max(0,preferredPage),pages.size()-1);
        for(int offset=0;offset<pages.size();offset++) {
            Page target=pages.get((page+offset)%pages.size());
            for(int c=0;c<CELLS;c++) if(target.cells[c]==null) { target.cells[c]=Item.app(key); save(); return true; }
        }
        if(pages.size()<8) { Page extra=new Page(); extra.cells[0]=Item.app(key); pages.add(extra); save(); return true; }
        return false;
    }
    Item get(boolean fromDock,int page,int cell) { return fromDock?dock[cell]:pages.get(page).cells[cell]; }
    void put(boolean inDock,int page,int cell,Item item) { if(inDock) dock[cell]=item; else pages.get(page).cells[cell]=item; }
    void move(boolean fromDock,int fromPage,int fromCell,boolean toDock,int toPage,int toCell) {
        if(fromDock==toDock && (fromDock || fromPage==toPage) && fromCell==toCell) return;
        Item source=get(fromDock,fromPage,fromCell),target=get(toDock,toPage,toCell);
        if(source==null) return;
        if(target!=null && !source.folder() && !toDock) {
            if(!target.folder()) target.name="Folder";
            if(!target.apps.contains(source.apps.get(0))) target.apps.add(source.apps.get(0));
            put(fromDock,fromPage,fromCell,null);
        } else {
            put(toDock,toPage,toCell,source);
            put(fromDock,fromPage,fromCell,target);
        }
        save();
    }
    void remove(boolean inDock,int page,int cell) { put(inDock,page,cell,null); save(); }
    void save() {
        try {
            JSONArray jsonPages=new JSONArray();
            for(Page page:pages) {
                JSONArray cells=new JSONArray();
                for(Item item:page.cells) cells.put(encode(item));
                jsonPages.put(new JSONObject().put("cells",cells).put("widget",page.widgetId));
            }
            JSONArray jsonDock=new JSONArray(); for(Item item:dock) jsonDock.put(encode(item));
            preferences.edit().putString("inner_layout",new JSONObject().put("pages",jsonPages).put("dock",jsonDock).toString()).apply();
        } catch(Exception error) { throw new IllegalStateException("Unable to save home layout",error); }
    }
    private static Object encode(Item item) throws Exception {
        if(item==null) return JSONObject.NULL;
        JSONObject data=new JSONObject().put("apps",new JSONArray(item.apps));
        if(item.name!=null) data.put("name",item.name);
        return data;
    }
    private static Item decode(JSONObject data) {
        if(data==null) return null;
        Item item=new Item(); if(data.has("name")) item.name=data.optString("name");
        JSONArray keys=data.optJSONArray("apps");
        if(keys!=null) for(int a=0;a<keys.length();a++) item.apps.add(keys.optString(a));
        return item.apps.isEmpty()?null:item;
    }
}
