package dev.retrofold.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

final class SkylineView extends View {
    private final Paint paint = new Paint();
    private LinearGradient background;
    private static final int[] HEIGHTS={40,65,50,90,55,35,72,110,60,85,44,65,95,48,70,55};
    SkylineView(Context context) { super(context); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh) {
        background=new LinearGradient(0,0,Math.max(1,w),Math.max(1,h),new int[]{0xFF0C101D,0xFF191A32,0xFF21182F},null,Shader.TileMode.CLAMP);
    }
    @Override protected void onDraw(Canvas canvas) {
        float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;
        paint.setShader(background);
        canvas.drawRect(0,0,w,h,paint); paint.setShader(null);
        paint.setColor(0x1672F5CA);
        float step=32*d;
        for(float x=0;x<w;x+=step) for(float y=0;y<h;y+=step) canvas.drawRect(x,y,x+d,y+d,paint);
        float bw=w/HEIGHTS.length;
        for(int i=0;i<HEIGHTS.length;i++) {
            float top=h-HEIGHTS[i]*d;
            paint.setColor(i%2==0?0xFF151629:0xFF1C1A30);
            canvas.drawRect(i*bw,top,(i+1)*bw-3*d,h,paint);
            paint.setColor(i%3==0?0x4472F5CA:0x44FF7BC8);
            for(float y=top+10*d;y<h;y+=14*d)
                canvas.drawRect(i*bw+7*d,y,i*bw+10*d,y+3*d,paint);
        }
    }
}
