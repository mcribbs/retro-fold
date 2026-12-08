package dev.retrofold.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

/** Horizontally paged home; vertical gestures remain available for the app drawer. */
final class HomePager extends HorizontalScrollView {
    interface Listener { void pageChanged(int page); void openDrawer(); }
    private final LinearLayout strip;
    private final Listener listener;
    private float startX,startY;
    private final int slop;
    private int page;
    private boolean horizontal,vertical,widgetGesture;
    private VelocityTracker velocity;
    HomePager(Context context,Listener listener) {
        super(context); this.listener=listener;
        setHorizontalScrollBarEnabled(false); setOverScrollMode(OVER_SCROLL_NEVER);
        setFillViewport(true); slop=ViewConfiguration.get(context).getScaledTouchSlop();
        strip=new LinearLayout(context); strip.setOrientation(LinearLayout.HORIZONTAL);
        addView(strip,new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.MATCH_PARENT));
    }
    void addPage(View view) { strip.addView(view,new LinearLayout.LayoutParams(1,LayoutParams.MATCH_PARENT)); }
    void select(int requested,boolean animate) {
        page=Math.max(0,Math.min(requested,strip.getChildCount()-1));
        if(animate) smoothScrollTo(page*getWidth(),0); else scrollTo(page*getWidth(),0);
        listener.pageChanged(page);
    }
    int selected() { return page; }
    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        int width=MeasureSpec.getSize(widthSpec);
        for(int p=0;p<strip.getChildCount();p++) {
            LinearLayout.LayoutParams params=(LinearLayout.LayoutParams)strip.getChildAt(p).getLayoutParams();
            params.width=width;
        }
        super.onMeasure(widthSpec,heightSpec);
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh) {
        super.onSizeChanged(w,h,oldw,oldh);
        post(() -> select(page,false));
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN) {
            startX=event.getX();startY=event.getY();horizontal=false;vertical=false;
            widgetGesture=touchesWidget(strip,event);
        } else if(event.getActionMasked()==MotionEvent.ACTION_MOVE) {
            if(widgetGesture)return super.dispatchTouchEvent(event);
            float dx=event.getX()-startX,dy=event.getY()-startY;
            if(!horizontal && dy<-slop*2 && Math.abs(dy)>Math.abs(dx)*1.4f) {
                if(!vertical) {
                    MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);cancel.recycle();vertical=true;
                }
                return true;
            }
            if(Math.abs(dx)>slop*2 && Math.abs(dx)>Math.abs(dy)*1.2f)horizontal=true;
        } else if((event.getActionMasked()==MotionEvent.ACTION_UP || event.getActionMasked()==MotionEvent.ACTION_CANCEL) && vertical) {
            boolean open=event.getActionMasked()==MotionEvent.ACTION_UP && startY-event.getY()>slop*4;
            vertical=false;resetVelocity();if(open)listener.openDrawer();return true;
        }
        return super.dispatchTouchEvent(event);
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if(widgetGesture)return false;
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN) {
            startX=event.getX();startY=event.getY();horizontal=false;vertical=false;
        } else if(event.getActionMasked()==MotionEvent.ACTION_MOVE) {
            float dx=event.getX()-startX,dy=event.getY()-startY;
            if(Math.abs(dx)>slop*2 && Math.abs(dx)>Math.abs(dy)*1.2f) horizontal=true;
            if(horizontal) return true;
        }
        return super.onInterceptTouchEvent(event);
    }
    @Override public boolean onTouchEvent(MotionEvent event) {
        if(velocity==null) velocity=VelocityTracker.obtain();
        velocity.addMovement(event);
        if(vertical) {
            if(event.getActionMasked()==MotionEvent.ACTION_UP) {
                if(startY-event.getY()>slop*4) listener.openDrawer();
                resetVelocity(); vertical=false;performClick();
            }
            return true;
        }
        boolean result=super.onTouchEvent(event);
        if(event.getActionMasked()==MotionEvent.ACTION_UP || event.getActionMasked()==MotionEvent.ACTION_CANCEL) {
            velocity.computeCurrentVelocity(1000);
            float speed=velocity.getXVelocity();
            int nearest=Math.round(getScrollX()/(float)Math.max(1,getWidth()));
            if(Math.abs(speed)>500) nearest=page+(speed<0?1:-1);
            select(nearest,true); resetVelocity();performClick();
        }
        return result;
    }
    private void resetVelocity() { if(velocity!=null) {velocity.recycle();velocity=null;} }
    private boolean touchesWidget(View view,MotionEvent event) {
        if(view instanceof android.appwidget.AppWidgetHostView) {
            android.graphics.Rect bounds=new android.graphics.Rect();
            return view.getGlobalVisibleRect(bounds) && bounds.contains((int)event.getRawX(),(int)event.getRawY());
        }
        if(view instanceof android.view.ViewGroup)for(int c=0;c<((android.view.ViewGroup)view).getChildCount();c++)
            if(touchesWidget(((android.view.ViewGroup)view).getChildAt(c),event))return true;
        return false;
    }
    @Override public boolean performClick() { super.performClick(); return true; }
}
